package com.example.businessmanagement2.ui.pos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.remote.SaleDto
import com.example.businessmanagement2.data.remote.SaleItemRequest
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.ProductRepository
import com.example.businessmanagement2.data.repository.PosRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject

@HiltViewModel
class PosViewModel @Inject constructor(
    private val posRepository: PosRepository,
    private val productRepository: ProductRepository,
    private val businessRepository: BusinessRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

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

    private val _lastCompletedSale = MutableStateFlow<SaleDto?>(null)
    val lastCompletedSale: StateFlow<SaleDto?> = _lastCompletedSale.asStateFlow()

    private val _uiState = MutableStateFlow<PosUiState>(PosUiState.Idle)
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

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

        viewModelScope.launch {
            _uiState.value = PosUiState.Loading
            val result = posRepository.completeSale(
                businessId = businessId,
                items = items,
                discountAmount = _orderDiscount.value,
                paymentMethod = _paymentMethod.value,
                notes = notes
            )
            if (result.isSuccess) {
                val sale = result.getOrNull()
                _lastCompletedSale.value = sale
                _cartItems.value = emptyList()
                _orderDiscount.value = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                _uiState.value = PosUiState.Success(sale)
                productRepository.fetchAndSyncProducts(businessId)
            } else {
                _uiState.value = PosUiState.Error(result.exceptionOrNull()?.message ?: "Checkout failed")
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
