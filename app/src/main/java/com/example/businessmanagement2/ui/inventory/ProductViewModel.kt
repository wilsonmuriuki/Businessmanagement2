package com.example.businessmanagement2.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.InventoryRepository
import com.example.businessmanagement2.data.repository.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProductViewModel @Inject constructor(
    private val productRepository: ProductRepository,
    private val businessRepository: BusinessRepository,
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    val searchQuery = MutableStateFlow("")
    val selectedCategory = MutableStateFlow<String?>(null)
    val lowStockOnly = MutableStateFlow(false)

    val allProducts: StateFlow<List<ProductEntity>> = activeBusiness.flatMapLatest { business ->
        if (business == null) flowOf(emptyList()) else productRepository.getActiveProductsFlow(business.id)
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val products: StateFlow<List<ProductEntity>> = combine(
        activeBusiness,
        searchQuery,
        selectedCategory,
        lowStockOnly
    ) { business, search, category, lowStock ->
        business?.id to Triple(search, category, lowStock)
    }.flatMapLatest { pair ->
        val businessId = pair?.first
        if (businessId == null) {
            flowOf(emptyList())
        } else {
            val (search, category, lowStock) = pair.second
            when {
                lowStock -> productRepository.getLowStockProductsFlow(businessId)
                search.isNotBlank() -> productRepository.searchProductsFlow(businessId, search)
                else -> productRepository.getActiveProductsFlow(businessId)
            }.map { list ->
                if (category != null) {
                    list.filter { it.category.equals(category, ignoreCase = true) }
                } else {
                    list
                }
            }
        }
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    private val _uiState = MutableStateFlow<ProductUiState>(ProductUiState.Idle)
    val uiState: StateFlow<ProductUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            activeBusiness.collect { business ->
                if (business != null) {
                    refreshProducts(business.id)
                }
            }
        }
    }

    fun refreshProducts(businessId: String) {
        viewModelScope.launch {
            _uiState.value = ProductUiState.Loading
            val result = productRepository.fetchAndSyncProducts(businessId, searchQuery.value, selectedCategory.value, lowStockOnly.value)
            if (result.isSuccess) {
                _uiState.value = ProductUiState.Success
            } else {
                _uiState.value = ProductUiState.Error(result.exceptionOrNull()?.message ?: "Failed to sync products")
            }
        }
    }

    fun createProduct(
        name: String,
        category: String,
        barcode: String?,
        baseUnit: String,
        sellingPrice: BigDecimal,
        purchaseCost: BigDecimal?,
        initialStock: BigDecimal,
        minStockThreshold: BigDecimal
    ) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = ProductUiState.Loading
            val result = productRepository.createProduct(businessId, name, category, barcode, baseUnit, sellingPrice, purchaseCost, initialStock, minStockThreshold)
            if (result.isSuccess) {
                _uiState.value = ProductUiState.Success
                refreshProducts(businessId)
            } else {
                _uiState.value = ProductUiState.Error(result.exceptionOrNull()?.message ?: "Failed to create product")
            }
        }
    }

    fun updateProduct(
        productId: String,
        name: String?,
        category: String?,
        barcode: String?,
        baseUnit: String?,
        sellingPrice: BigDecimal?,
        purchaseCost: BigDecimal?,
        minStockThreshold: BigDecimal?
    ) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = ProductUiState.Loading
            val result = productRepository.updateProduct(businessId, productId, name, category, barcode, baseUnit, sellingPrice, purchaseCost, minStockThreshold)
            if (result.isSuccess) {
                _uiState.value = ProductUiState.Success
                refreshProducts(businessId)
            } else {
                _uiState.value = ProductUiState.Error(result.exceptionOrNull()?.message ?: "Failed to update product")
            }
        }
    }

    fun archiveProduct(productId: String) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = ProductUiState.Loading
            val result = productRepository.archiveProduct(businessId, productId)
            if (result.isSuccess) {
                _uiState.value = ProductUiState.Success
                refreshProducts(businessId)
            } else {
                _uiState.value = ProductUiState.Error(result.exceptionOrNull()?.message ?: "Failed to archive product")
            }
        }
    }

    fun recordReceiveStock(
        productId: String,
        quantity: BigDecimal,
        unit: String,
        purchaseCost: BigDecimal?,
        onResult: (Boolean, String?) -> Unit
    ) {
        val businessId = activeBusiness.value?.id ?: run {
            onResult(false, "No active business")
            return
        }
        viewModelScope.launch {
            val result = inventoryRepository.recordMovement(
                businessId = businessId,
                productId = productId,
                movementType = "STOCK_IN",
                quantity = quantity,
                unit = unit,
                unitPurchaseCost = purchaseCost,
                reason = "Receive stock"
            )
            if (result.isSuccess) {
                refreshProducts(businessId)
                onResult(true, null)
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "Failed to receive stock")
            }
        }
    }
}

sealed interface ProductUiState {
    object Idle : ProductUiState
    object Loading : ProductUiState
    object Success : ProductUiState
    data class Error(val message: String) : ProductUiState
}
