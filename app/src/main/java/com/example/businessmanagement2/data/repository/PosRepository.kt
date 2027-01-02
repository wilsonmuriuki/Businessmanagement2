package com.example.businessmanagement2.data.repository

import android.content.Context
import androidx.work.*
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import com.example.businessmanagement2.data.remote.CompleteSaleRequest
import com.example.businessmanagement2.data.remote.MpesaTransactionDto
import com.example.businessmanagement2.data.remote.PosApiService
import com.example.businessmanagement2.data.remote.SaleDto
import com.example.businessmanagement2.data.remote.SaleItemDto
import com.example.businessmanagement2.data.remote.SaleItemRequest
import com.example.businessmanagement2.data.remote.TenderDto
import com.example.businessmanagement2.data.remote.TenderRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosRepository @Inject constructor(
    private val posApiService: PosApiService,
    private val saleDao: SaleDao,
    private val productDao: ProductDao,
    private val syncManager: SyncManager,
    @ApplicationContext private val context: Context
) {
    fun getSalesFlow(businessId: String): Flow<List<SaleEntity>> =
        saleDao.getSalesFlow(businessId)

    suspend fun getUnmatchedMpesaTransactions(
        businessId: String,
        amount: BigDecimal? = null,
        sinceMinutes: Int = 60,
        includeAll: Boolean = false
    ): Result<List<MpesaTransactionDto>> {
        return try {
            val response = posApiService.getUnmatchedMpesaTransactions(businessId, amount, sinceMinutes, includeAll)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: emptyList())
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch unmatched M-Pesa transactions"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeSale(
        businessId: String,
        items: List<SaleItemRequest>,
        discountAmount: BigDecimal,
        paymentMethod: String,
        notes: String?,
        tenders: List<TenderRequest>? = null,
        mpesaReceiptCode: String? = null,
        senderName: String? = null,
        mpesaTimestamp: String? = null
    ): Result<SaleDto> {
        val clientOpId = UUID.randomUUID()
        val saleId = UUID.randomUUID().toString()
        val receiptNum = "RCP-" + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) + "-" + UUID.randomUUID().toString().take(6).uppercase()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val nowStr = dateFormat.format(Date())

        return try {
            val request = CompleteSaleRequest(
                id = saleId,
                receiptNumber = receiptNum,
                soldAt = nowStr,
                items = items,
                discountAmount = discountAmount,
                paymentMethod = paymentMethod,
                notes = notes,
                clientOperationId = clientOpId,
                tenders = tenders,
                mpesaReceiptCode = mpesaReceiptCode,
                senderName = senderName,
                mpesaTimestamp = mpesaTimestamp
            )
            val response = posApiService.completeSale(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                processSaleLocally(dto)
                Result.success(dto)
            } else {
                val errorMsg = response.body()?.message ?: response.errorBody()?.string() ?: "Checkout failed (HTTP ${response.code()})"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: IOException) {
            try {
                val localDto = processOfflineSaleLocally(businessId, items, discountAmount, paymentMethod, notes, clientOpId, saleId, receiptNum, nowStr, tenders, mpesaReceiptCode, senderName, mpesaTimestamp)
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val oneTimeRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context).enqueue(oneTimeRequest)

                Result.success(localDto)
            } catch (inner: Exception) {
                Result.failure(inner)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun processSaleLocally(dto: SaleDto) {
        val firstMpesaCode = dto.tenders?.firstOrNull { it.mpesaReceiptCode != null }?.mpesaReceiptCode
        val firstSender = dto.tenders?.firstOrNull { it.senderName != null }?.senderName
        val firstTime = dto.tenders?.firstOrNull { it.mpesaTimestamp != null }?.mpesaTimestamp

        val saleEntity = SaleEntity(
            id = dto.id,
            businessId = dto.businessId,
            receiptNumber = dto.receiptNumber,
            recordedByUserId = dto.recordedByUserId,
            subtotalAmount = dto.subtotalAmount,
            discountAmount = dto.discountAmount,
            totalAmount = dto.totalAmount,
            totalCost = dto.totalCost,
            grossProfit = dto.grossProfit,
            paymentMethod = dto.paymentMethod,
            notes = dto.notes,
            soldAt = dto.soldAt,
            paidTotal = dto.paidTotal ?: dto.totalAmount,
            status = dto.status ?: "PAID",
            mpesaReceiptCode = firstMpesaCode,
            senderName = firstSender,
            mpesaTimestamp = firstTime
        )
        saleDao.insertSale(saleEntity)

        val itemEntities = dto.items.map { itemDto ->
            SaleItemEntity(
                id = itemDto.id ?: UUID.randomUUID().toString(),
                saleId = dto.id,
                businessId = dto.businessId,
                productId = itemDto.productId,
                productNameSnapshot = itemDto.productNameSnapshot ?: "",
                baseUnitSnapshot = itemDto.baseUnitSnapshot ?: "UNIT",
                inputQuantity = itemDto.inputQuantity ?: BigDecimal.ONE,
                inputUnit = itemDto.inputUnit ?: "UNIT",
                baseQuantity = itemDto.baseQuantity ?: BigDecimal.ONE,
                unitSellingPrice = itemDto.unitSellingPrice ?: BigDecimal.ZERO,
                unitPurchaseCost = itemDto.unitPurchaseCost,
                lineDiscount = itemDto.lineDiscount ?: BigDecimal.ZERO,
                lineTotal = itemDto.lineTotal ?: BigDecimal.ZERO,
                lineCost = itemDto.lineCost,
                lineProfit = itemDto.lineProfit
            )
        }
        saleDao.insertSaleItems(itemEntities)

        if (dto.tenders != null && dto.tenders.isNotEmpty()) {
            val tenderEntities = dto.tenders.map { t ->
                ReceiptTenderEntity(
                    id = t.id ?: UUID.randomUUID().toString(),
                    saleId = dto.id,
                    businessId = dto.businessId,
                    tenderType = t.tenderType ?: "CASH",
                    amount = t.amount ?: BigDecimal.ZERO,
                    mpesaReceiptCode = t.mpesaReceiptCode,
                    senderName = t.senderName,
                    mpesaTimestamp = t.mpesaTimestamp,
                    createdAt = t.createdAt ?: dto.soldAt
                )
            }
            saleDao.insertReceiptTenders(tenderEntities)
        }

        for (itemDto in dto.items) {
            val product = productDao.getProductById(itemDto.productId)
            if (product != null) {
                val newStock = product.currentStock.subtract(itemDto.baseQuantity)
                productDao.insertProduct(product.copy(currentStock = newStock))
            }
        }
    }

    private suspend fun processOfflineSaleLocally(
        businessId: String,
        items: List<SaleItemRequest>,
        discountAmount: BigDecimal,
        paymentMethod: String,
        notes: String?,
        clientOpId: UUID,
        preassignedId: String,
        preassignedReceipt: String,
        preassignedSoldAt: String,
        tenders: List<TenderRequest>?,
        mpesaReceiptCode: String?,
        senderName: String?,
        mpesaTimestamp: String?
    ): SaleDto {
        val saleId = preassignedId
        val receiptNum = preassignedReceipt
        val nowStr = preassignedSoldAt

        var subtotal = BigDecimal.ZERO
        var totalCost = BigDecimal.ZERO
        val itemDtos = items.map { req ->
            val product = productDao.getProductById(req.productId)
            val pName = product?.name ?: "Product"
            val unit = product?.baseUnit ?: "UNIT"
            val price = product?.sellingPrice ?: BigDecimal.ZERO
            val cost = product?.purchaseCost ?: BigDecimal.ZERO
            val lineTot = price.multiply(req.quantity).subtract(req.lineDiscount)
            subtotal = subtotal.add(lineTot)
            val lineCost = cost.multiply(req.quantity)
            totalCost = totalCost.add(lineCost)

            SaleItemDto(
                id = UUID.randomUUID().toString(),
                productId = req.productId,
                productNameSnapshot = pName,
                baseUnitSnapshot = unit,
                inputQuantity = req.quantity,
                inputUnit = req.unit,
                baseQuantity = req.quantity,
                unitSellingPrice = price,
                unitPurchaseCost = cost,
                lineDiscount = req.lineDiscount,
                lineTotal = lineTot,
                lineCost = lineCost,
                lineProfit = lineTot.subtract(lineCost)
            )
        }

        val totalAmt = subtotal.subtract(discountAmount).max(BigDecimal.ZERO)
        val grossProf = totalAmt.subtract(totalCost)

        val tenderDtos = tenders?.map { t ->
            TenderDto(
                id = UUID.randomUUID().toString(),
                saleId = saleId,
                businessId = businessId,
                tenderType = t.tenderType,
                amount = t.amount,
                mpesaReceiptCode = t.mpesaReceiptCode ?: mpesaReceiptCode,
                senderName = t.senderName ?: senderName,
                mpesaTimestamp = t.mpesaTimestamp ?: mpesaTimestamp,
                createdAt = nowStr
            )
        } ?: listOf(
            TenderDto(
                id = UUID.randomUUID().toString(),
                saleId = saleId,
                businessId = businessId,
                tenderType = paymentMethod,
                amount = totalAmt,
                mpesaReceiptCode = mpesaReceiptCode,
                senderName = senderName,
                mpesaTimestamp = mpesaTimestamp,
                createdAt = nowStr
            )
        )

        val dto = SaleDto(
            id = saleId,
            businessId = businessId,
            receiptNumber = receiptNum,
            recordedByUserId = UUID.randomUUID().toString(),
            subtotalAmount = subtotal,
            discountAmount = discountAmount,
            totalAmount = totalAmt,
            totalCost = totalCost,
            grossProfit = grossProf,
            paymentMethod = paymentMethod,
            paidTotal = totalAmt,
            status = "PAID",
            notes = notes,
            soldAt = nowStr,
            items = itemDtos,
            tenders = tenderDtos,
            lowOrNegativeStockWarnings = emptyList()
        )

        processSaleLocally(dto)

        val payload = mapOf(
            "clientOperationId" to clientOpId.toString(),
            "items" to items,
            "discountAmount" to discountAmount,
            "paymentMethod" to paymentMethod,
            "notes" to notes,
            "tenders" to tenders,
            "mpesaReceiptCode" to mpesaReceiptCode,
            "senderName" to senderName,
            "mpesaTimestamp" to mpesaTimestamp
        )
        syncManager.enqueueOperation(businessId, "CREATE_SALE", payload)

        return dto
    }
}
