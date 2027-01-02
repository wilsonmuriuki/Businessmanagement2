package com.example.businessmanagement2.ui.pos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import com.example.businessmanagement2.data.remote.MpesaTransactionDto
import com.example.businessmanagement2.data.remote.SaleDto
import com.example.businessmanagement2.data.remote.SaleItemRequest
import com.example.businessmanagement2.data.remote.TenderRequest
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.PosRepository
import com.example.businessmanagement2.data.repository.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.businessmanagement2.util.BigDecimalFormatting
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class PosViewModel @Inject constructor(
    private val posRepository: PosRepository,
    private val productRepository: ProductRepository,
    private val businessRepository: BusinessRepository,
    private val saleDao: SaleDao,
    private val productDao: ProductDao
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val parkedSales: StateFlow<List<SaleEntity>> = activeBusiness.flatMapLatest { b ->
        if (b == null) flowOf(emptyList()) else saleDao.getParkedSalesFlow(b.id)
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val allLocalSales: StateFlow<List<SaleEntity>> = activeBusiness.flatMapLatest { b ->
        if (b == null) flowOf(emptyList()) else saleDao.getSalesFlow(b.id)
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    suspend fun getSaleDetails(saleId: String): Pair<List<SaleItemEntity>, List<ReceiptTenderEntity>> {
        val items = saleDao.getSaleItems(saleId)
        val tenders = saleDao.getSaleTenders(saleId)
        return items to tenders
    }

    val searchQuery = MutableStateFlow("")

    val products: StateFlow<List<ProductEntity>> = combine(
        activeBusiness,
        searchQuery
    ) { business, search ->
        business?.id to search
    }.flatMapLatest { pair ->
        val businessId = pair?.first
        val search = pair?.second ?: ""
        if (businessId == null) {
            flowOf(emptyList())
        } else if (search.isNotBlank()) {
            productRepository.searchProductsFlow(businessId, search)
        } else {
            productRepository.getActiveProductsFlow(businessId)
        }
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _orderDiscount = MutableStateFlow(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
    val orderDiscount: StateFlow<BigDecimal> = _orderDiscount.asStateFlow()

    private val _paymentMethod = MutableStateFlow("CASH")
    val paymentMethod: StateFlow<String> = _paymentMethod.asStateFlow()

    private val _tenders = MutableStateFlow<List<TenderRequest>>(emptyList())
    val tenders: StateFlow<List<TenderRequest>> = _tenders.asStateFlow()

    private val _unmatchedTransactions = MutableStateFlow<List<MpesaTransactionDto>>(emptyList())
    val unmatchedTransactions: StateFlow<List<MpesaTransactionDto>> = _unmatchedTransactions.asStateFlow()

    val showAllTransactions = MutableStateFlow(false)

    private val _lastCompletedSale = MutableStateFlow<SaleDto?>(null)
    val lastCompletedSale: StateFlow<SaleDto?> = _lastCompletedSale.asStateFlow()

    private val _notFoundBarcode = MutableStateFlow<String?>(null)
    val notFoundBarcode: StateFlow<String?> = _notFoundBarcode.asStateFlow()

    private val _uiState = MutableStateFlow<PosUiState>(PosUiState.Idle)
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    private var currentBusinessId: String? = null
    private var pollingJob: Job? = null

    init {
        viewModelScope.launch {
            activeBusiness.collect { business ->
                val newId = business?.id
                if (newId != currentBusinessId) {
                    currentBusinessId = newId
                    clearCartAndState()
                }
            }
        }
    }

    fun setScannedNotFoundBarcode(barcode: String) {
        _notFoundBarcode.value = barcode
    }

    fun clearNotFoundBarcode() {
        _notFoundBarcode.value = null
    }

    fun clearCartAndState() {
        _cartItems.value = emptyList()
        searchQuery.value = ""
        _orderDiscount.value = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        _paymentMethod.value = "CASH"
        _tenders.value = emptyList()
        _unmatchedTransactions.value = emptyList()
        showAllTransactions.value = false
        _lastCompletedSale.value = null
        _notFoundBarcode.value = null
        _uiState.value = PosUiState.Idle
        stopPolling()
    }

    fun startPollingUnmatched(amount: BigDecimal?) {
        stopPolling()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                fetchUnmatchedMpesaTransactions(amount, showAllTransactions.value)
                delay(2500)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun fetchUnmatchedMpesaTransactions(amount: BigDecimal? = null, includeAll: Boolean = false) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            val result = posRepository.getUnmatchedMpesaTransactions(businessId, if (includeAll) null else amount, 60, includeAll)
            if (result.isSuccess) {
                _unmatchedTransactions.value = result.getOrDefault(emptyList())
            }
        }
    }

    fun parkSale() {
        val bId = activeBusiness.value?.id ?: return
        val items = _cartItems.value
        if (items.isEmpty()) return

        viewModelScope.launch {
            val saleId = UUID.randomUUID().toString()
            val receiptNum = "HOLD-${System.currentTimeMillis().toString().takeLast(6)}"
            val nowStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())

            var subtotal = BigDecimal.ZERO
            val itemEntities = items.map { cartItem ->
                val lineTot = cartItem.product.sellingPrice.multiply(cartItem.quantity).setScale(2, RoundingMode.HALF_UP)
                subtotal = subtotal.add(lineTot)
                SaleItemEntity(
                    id = UUID.randomUUID().toString(),
                    saleId = saleId,
                    businessId = bId,
                    productId = cartItem.product.id,
                    productNameSnapshot = cartItem.product.name,
                    baseUnitSnapshot = cartItem.product.baseUnit,
                    inputQuantity = cartItem.quantity,
                    inputUnit = cartItem.unit,
                    baseQuantity = cartItem.quantity,
                    unitSellingPrice = cartItem.product.sellingPrice,
                    unitPurchaseCost = cartItem.product.purchaseCost,
                    lineDiscount = cartItem.lineDiscount,
                    lineTotal = lineTot,
                    lineCost = cartItem.product.purchaseCost?.multiply(cartItem.quantity),
                    lineProfit = lineTot.subtract(cartItem.product.purchaseCost?.multiply(cartItem.quantity) ?: BigDecimal.ZERO)
                )
            }

            val totalAmt = subtotal.subtract(_orderDiscount.value).max(BigDecimal.ZERO)
            val saleEntity = SaleEntity(
                id = saleId,
                businessId = bId,
                receiptNumber = receiptNum,
                recordedByUserId = "local",
                subtotalAmount = subtotal,
                discountAmount = _orderDiscount.value,
                totalAmount = totalAmt,
                totalCost = null,
                grossProfit = null,
                paymentMethod = "PARKED",
                notes = "Parked Cart",
                soldAt = nowStr,
                paidTotal = BigDecimal.ZERO,
                status = "PARKED"
            )

            saleDao.insertSale(saleEntity)
            saleDao.insertSaleItems(itemEntities)
            clearCartAndState()
        }
    }

    fun restoreParkedSale(saleId: String) {
        viewModelScope.launch {
            val items = saleDao.getSaleItems(saleId)
            val sale = saleDao.getSaleById(saleId) ?: return@launch

            val cartItemsList = items.mapNotNull { itemEntity ->
                val product = productDao.getProductById(itemEntity.productId) ?: return@mapNotNull null
                CartItem(
                    product = product,
                    quantity = itemEntity.inputQuantity,
                    unit = itemEntity.inputUnit,
                    lineDiscount = itemEntity.lineDiscount
                )
            }

            _cartItems.value = cartItemsList
            _orderDiscount.value = sale.discountAmount

            saleDao.deleteSaleItems(saleId)
            saleDao.deleteSale(saleId)
        }
    }

    fun deleteParkedSale(saleId: String) {
        viewModelScope.launch {
            saleDao.deleteSaleItems(saleId)
            saleDao.deleteSale(saleId)
        }
    }

    fun addTender(tender: TenderRequest) {
        _tenders.value = _tenders.value + tender
    }

    fun removeTender(index: Int) {
        val current = _tenders.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _tenders.value = current
        }
    }

    fun clearTenders() {
        _tenders.value = emptyList()
    }

    fun addToCart(product: ProductEntity, quantity: BigDecimal = BigDecimal.ONE.setScale(3, RoundingMode.HALF_UP), unit: String = product.baseUnit) {
        val current = _cartItems.value.toMutableList()
        val existingIndex = current.indexOfFirst { it.product.id == product.id && it.unit.equals(unit, ignoreCase = true) }
        if (existingIndex >= 0) {
            val item = current[existingIndex]
            val newQty = item.quantity.add(quantity).setScale(3, RoundingMode.HALF_UP)
            current[existingIndex] = item.copy(quantity = newQty)
        } else {
            current.add(CartItem(product, quantity.setScale(3, RoundingMode.HALF_UP), unit, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)))
        }
        _cartItems.value = current
    }

    fun incrementQuantity(productId: String, unit: String) {
        val current = _cartItems.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.unit.equals(unit, ignoreCase = true) }
        if (index >= 0) {
            val item = current[index]
            val step = if (item.unit.uppercase() in listOf("KG", "G", "L", "ML")) BigDecimal("0.25") else BigDecimal.ONE
            val newQty = item.quantity.add(step).setScale(3, RoundingMode.HALF_UP)
            current[index] = item.copy(quantity = newQty)
            _cartItems.value = current
        }
    }

    fun decrementQuantity(productId: String, unit: String) {
        val current = _cartItems.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.unit.equals(unit, ignoreCase = true) }
        if (index >= 0) {
            val item = current[index]
            val step = if (item.unit.uppercase() in listOf("KG", "G", "L", "ML")) BigDecimal("0.25") else BigDecimal.ONE
            val newQty = item.quantity.subtract(step).setScale(3, RoundingMode.HALF_UP)
            if (newQty <= BigDecimal.ZERO) {
                current.removeAt(index)
            } else {
                current[index] = item.copy(quantity = newQty)
            }
            _cartItems.value = current
        }
    }

    fun updateCartQuantity(productId: String, unit: String, quantity: BigDecimal) {
        val current = _cartItems.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.unit.equals(unit, ignoreCase = true) }
        if (index >= 0) {
            val scaleQty = quantity.setScale(3, RoundingMode.HALF_UP)
            if (scaleQty <= BigDecimal.ZERO) {
                current.removeAt(index)
            } else {
                current[index] = current[index].copy(quantity = scaleQty)
            }
            _cartItems.value = current
        }
    }

    fun removeFromCart(productId: String, unit: String) {
        _cartItems.value = _cartItems.value.filterNot { it.product.id == productId && it.unit.equals(unit, ignoreCase = true) }
    }

    fun setOrderDiscount(discount: BigDecimal) {
        _orderDiscount.value = discount.setScale(2, RoundingMode.HALF_UP)
    }

    fun setPaymentMethod(method: String) {
        _paymentMethod.value = method
        if (method == "MPESA") {
            startPollingUnmatched(null)
        } else {
            stopPolling()
        }
    }

    fun completeSale(notes: String? = null) {
        val businessId = activeBusiness.value?.id ?: return
        val items = _cartItems.value.map {
            SaleItemRequest(
                productId = it.product.id,
                quantity = it.quantity,
                unit = it.unit,
                lineDiscount = it.lineDiscount
            )
        }
        if (items.isEmpty()) return

        val subtotal = _cartItems.value.fold(BigDecimal.ZERO) { acc, item ->
            acc.add(item.product.sellingPrice.multiply(item.quantity))
        }.setScale(2, RoundingMode.HALF_UP)
        val grandTotal = subtotal.subtract(_orderDiscount.value).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val paidTotal = _tenders.value.fold(BigDecimal.ZERO) { acc, t -> acc.add(t.amount) }.setScale(2, RoundingMode.HALF_UP)

        if (_paymentMethod.value == "SPLIT" && _tenders.value.isEmpty()) {
            _uiState.value = PosUiState.Error("Split payment requires valid tenders matching cart total.")
            return
        }

        if (_tenders.value.isNotEmpty() && paidTotal.compareTo(grandTotal) < 0) {
            val needed = grandTotal.subtract(paidTotal)
            _uiState.value = PosUiState.Error("Collect ${BigDecimalFormatting.formatKes(needed)} more to complete sale")
            return
        }

        viewModelScope.launch {
            _uiState.value = PosUiState.Loading
            val result = posRepository.completeSale(
                businessId = businessId,
                items = items,
                discountAmount = _orderDiscount.value,
                paymentMethod = if (_tenders.value.isNotEmpty()) "SPLIT" else _paymentMethod.value,
                notes = notes,
                tenders = if (_tenders.value.isNotEmpty()) _tenders.value else null
            )
            if (result.isSuccess) {
                val sale = result.getOrNull()
                _lastCompletedSale.value = sale
                _cartItems.value = emptyList()
                _tenders.value = emptyList()
                _orderDiscount.value = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                _uiState.value = PosUiState.Success(sale)
                stopPolling()
                productRepository.fetchAndSyncProducts(businessId)
            } else {
                val err = result.exceptionOrNull()?.message ?: "Checkout failed"
                _uiState.value = PosUiState.Error(err)
            }
        }
    }

    fun clearLastSale() {
        _lastCompletedSale.value = null
        _uiState.value = PosUiState.Idle
    }
}

data class CartItem(
    val product: ProductEntity,
    val quantity: BigDecimal,
    val unit: String,
    val lineDiscount: BigDecimal
)

sealed interface PosUiState {
    object Idle : PosUiState
    object Loading : PosUiState
    data class Success(val sale: SaleDto?) : PosUiState
    data class Error(val message: String) : PosUiState
}
