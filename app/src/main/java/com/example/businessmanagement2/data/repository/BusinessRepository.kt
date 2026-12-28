package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.BusinessDao
import com.example.businessmanagement2.data.local.entity.BusinessEntity
import com.example.businessmanagement2.data.remote.BusinessApiService
import com.example.businessmanagement2.data.remote.CreateBusinessRequest
import com.example.businessmanagement2.data.remote.MpesaSettingsRequest
import com.example.businessmanagement2.data.remote.UpdateBusinessRequest
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BusinessRepository @Inject constructor(
    private val businessApiService: BusinessApiService,
    private val businessDao: BusinessDao,
    private val tokenStorage: TokenStorage
) {
    val activeBusinessFlow: Flow<BusinessEntity?> = businessDao.getActiveBusinessFlow()
    val allBusinessesFlow: Flow<List<BusinessEntity>> = businessDao.getAllBusinessesFlow()

    suspend fun fetchAndSyncUserBusinesses(): Result<List<BusinessEntity>> {
        return try {
            val response = businessApiService.getUserBusinesses()
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
                val activeId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()

                val entities = dtos.mapIndexed { index, dto ->
                    val isSelected = if (!activeId.isNullOrBlank()) {
                        dto.id == activeId
                    } else {
                        index == 0
                    }
                    BusinessEntity(
                        id = dto.id,
                        name = dto.name,
                        businessType = dto.businessType,
                        location = dto.location,
                        contactPhone = dto.contactPhone,
                        currencyCode = dto.currencyCode,
                        role = dto.role,
                        subscriptionStatus = dto.subscription?.status ?: "TRIALING",
                        monthlyAmount = dto.subscription?.monthlyAmount ?: "300.00",
                        trialEndsAt = dto.subscription?.trialEndsAt,
                        isActiveBusiness = isSelected,
                        tillNumber = dto.tillNumber,
                        mpesaStoreNumber = dto.mpesaStoreNumber,
                        mpesaTillNumber = dto.mpesaTillNumber,
                        mpesaC2bStatus = dto.mpesaC2bStatus
                    )
                }

                // Upsert businesses instead of clearing table first to prevent empty emissions
                businessDao.insertBusinesses(entities)

                if (entities.isNotEmpty() && (activeId.isNullOrBlank() || entities.none { it.id == activeId })) {
                    val firstId = entities.first().id
                    tokenStorage.saveActiveBusinessId(firstId)
                    businessDao.setActiveBusiness(firstId)
                }

                Result.success(entities)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch businesses"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createBusiness(
        name: String,
        businessType: String,
        location: String,
        contactPhone: String,
        currencyCode: String = "KES"
    ): Result<BusinessEntity> {
        return try {
            val request = CreateBusinessRequest(name, businessType, location, contactPhone, currencyCode)
            val response = businessApiService.createBusiness(request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val entity = BusinessEntity(
                    id = dto.id,
                    name = dto.name,
                    businessType = dto.businessType,
                    location = dto.location,
                    contactPhone = dto.contactPhone,
                    currencyCode = dto.currencyCode,
                    role = dto.role,
                    subscriptionStatus = dto.subscription?.status ?: "TRIALING",
                    monthlyAmount = dto.subscription?.monthlyAmount ?: "300.00",
                    trialEndsAt = dto.subscription?.trialEndsAt,
                    isActiveBusiness = true,
                    tillNumber = dto.tillNumber,
                    mpesaStoreNumber = dto.mpesaStoreNumber,
                    mpesaTillNumber = dto.mpesaTillNumber,
                    mpesaC2bStatus = dto.mpesaC2bStatus
                )
                businessDao.clearActiveBusinesses()
                businessDao.insertBusiness(entity)
                tokenStorage.saveActiveBusinessId(entity.id)
                businessDao.setActiveBusiness(entity.id)
                Result.success(entity)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to create business"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateBusiness(
        businessId: String,
        name: String?,
        businessType: String?,
        location: String?,
        contactPhone: String?,
        currencyCode: String?
    ): Result<BusinessEntity> {
        return try {
            val request = UpdateBusinessRequest(name, businessType, location, contactPhone, currencyCode)
            val response = businessApiService.updateBusiness(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val existing = businessDao.getBusinessById(businessId)
                val entity = BusinessEntity(
                    id = dto.id,
                    name = dto.name,
                    businessType = dto.businessType,
                    location = dto.location,
                    contactPhone = dto.contactPhone,
                    currencyCode = dto.currencyCode,
                    role = dto.role,
                    subscriptionStatus = dto.subscription?.status ?: existing?.subscriptionStatus ?: "TRIALING",
                    monthlyAmount = dto.subscription?.monthlyAmount ?: existing?.monthlyAmount ?: "300.00",
                    trialEndsAt = dto.subscription?.trialEndsAt ?: existing?.trialEndsAt,
                    isActiveBusiness = existing?.isActiveBusiness ?: true,
                    tillNumber = dto.tillNumber ?: existing?.tillNumber,
                    mpesaStoreNumber = dto.mpesaStoreNumber ?: existing?.mpesaStoreNumber,
                    mpesaTillNumber = dto.mpesaTillNumber ?: existing?.mpesaTillNumber,
                    mpesaC2bStatus = dto.mpesaC2bStatus ?: existing?.mpesaC2bStatus ?: "NOT_CONFIGURED"
                )
                businessDao.insertBusiness(entity)
                Result.success(entity)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to update business"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMpesaSettings(
        businessId: String,
        storeNumber: String,
        tillNumber: String
    ): Result<BusinessEntity> {
        return try {
            val request = MpesaSettingsRequest(storeNumber, tillNumber)
            val response = businessApiService.updateMpesaSettings(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val existing = businessDao.getBusinessById(businessId)
                val entity = BusinessEntity(
                    id = dto.id,
                    name = dto.name,
                    businessType = dto.businessType,
                    location = dto.location,
                    contactPhone = dto.contactPhone,
                    currencyCode = dto.currencyCode,
                    role = dto.role,
                    subscriptionStatus = dto.subscription?.status ?: existing?.subscriptionStatus ?: "TRIALING",
                    monthlyAmount = dto.subscription?.monthlyAmount ?: existing?.monthlyAmount ?: "300.00",
                    trialEndsAt = dto.subscription?.trialEndsAt ?: existing?.trialEndsAt,
                    isActiveBusiness = existing?.isActiveBusiness ?: true,
                    tillNumber = dto.tillNumber ?: existing?.tillNumber,
                    mpesaStoreNumber = dto.mpesaStoreNumber,
                    mpesaTillNumber = dto.mpesaTillNumber,
                    mpesaC2bStatus = dto.mpesaC2bStatus
                )
                businessDao.insertBusiness(entity)
                Result.success(entity)
            } else {
                val errorMsg = response.errorBody()?.string()?.let { errorJson ->
                    try {
                        val parsed = Gson().fromJson(errorJson, Map::class.java)
                        parsed["message"]?.toString()
                    } catch (e: Exception) {
                        null
                    }
                } ?: "Failed to update M-Pesa settings"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun switchActiveBusiness(businessId: String) {
        tokenStorage.saveActiveBusinessId(businessId)
        businessDao.clearActiveBusinesses()
        businessDao.setActiveBusiness(businessId)
    }
}
