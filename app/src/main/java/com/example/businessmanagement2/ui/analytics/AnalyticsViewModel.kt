package com.example.businessmanagement2.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.remote.InventoryRecommendationsDto
import com.example.businessmanagement2.data.remote.ProductAnalyticsDto
import com.example.businessmanagement2.data.remote.SalesAnalyticsDto
import com.example.businessmanagement2.data.repository.AnalyticsRepository
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.PosRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val analyticsRepository: AnalyticsRepository,
    private val businessRepository: BusinessRepository,
    private val posRepository: PosRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val salesFlow: StateFlow<List<SaleEntity>> = activeBusiness.flatMapLatest { b ->
        if (b == null) flowOf(emptyList()) else posRepository.getSalesFlow(b.id)
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val tendersFlow: StateFlow<List<ReceiptTenderEntity>> = activeBusiness.flatMapLatest { b ->
        if (b == null) flowOf(emptyList()) else analyticsRepository.getTendersFlow(b.id)
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val cashDrawerTotal: StateFlow<BigDecimal> = tendersFlow.map { tenders ->
        tenders.filter { it.tenderType.equals("CASH", ignoreCase = true) }
            .fold(BigDecimal.ZERO) { acc, t -> acc.add(t.amount) }
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = BigDecimal.ZERO)

    val mpesaTillTotal: StateFlow<BigDecimal> = tendersFlow.map { tenders ->
        tenders.filter { it.tenderType.equals("MPESA_TILL", ignoreCase = true) || it.tenderType.equals("MPESA", ignoreCase = true) }
            .fold(BigDecimal.ZERO) { acc, t -> acc.add(t.amount) }
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = BigDecimal.ZERO)

    val selectedDays = MutableStateFlow(30)
    val selectedGranularity = MutableStateFlow("DAILY")

    private val _salesAnalytics = MutableStateFlow<SalesAnalyticsDto?>(null)
    val salesAnalytics: StateFlow<SalesAnalyticsDto?> = _salesAnalytics.asStateFlow()

    private val _productAnalytics = MutableStateFlow<ProductAnalyticsDto?>(null)
    val productAnalytics: StateFlow<ProductAnalyticsDto?> = _productAnalytics.asStateFlow()

    private val _recommendations = MutableStateFlow<InventoryRecommendationsDto?>(null)
    val recommendations: StateFlow<InventoryRecommendationsDto?> = _recommendations.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _uiState = MutableStateFlow<AnalyticsUiState>(AnalyticsUiState.Loading)
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            activeBusiness.collect { business ->
                if (business != null) {
                    loadAllAnalytics()
                }
            }
        }
    }

    fun setPeriod(days: Int) {
        selectedDays.value = days
        loadAllAnalytics()
    }

    fun setGranularity(granularity: String) {
        selectedGranularity.value = granularity
        loadAllAnalytics()
    }

    fun loadAllAnalytics() {
        viewModelScope.launch {
            _uiState.value = AnalyticsUiState.Loading
            val salesRes = analyticsRepository.getSalesAnalytics(selectedGranularity.value, selectedDays.value)
            val prodRes = analyticsRepository.getProductAnalytics(selectedDays.value)
            val recRes = analyticsRepository.getInventoryRecommendations()

            if (salesRes.isSuccess) _salesAnalytics.value = salesRes.getOrNull()
            if (prodRes.isSuccess) _productAnalytics.value = prodRes.getOrNull()
            if (recRes.isSuccess) _recommendations.value = recRes.getOrNull()

            val isIOError = salesRes.exceptionOrNull() is IOException ||
                    prodRes.exceptionOrNull() is IOException ||
                    recRes.exceptionOrNull() is IOException

            _isOffline.value = isIOError

            if (salesRes.isSuccess || prodRes.isSuccess || recRes.isSuccess) {
                _uiState.value = AnalyticsUiState.Content
            } else {
                val msg = salesRes.exceptionOrNull()?.message
                    ?: prodRes.exceptionOrNull()?.message
                    ?: recRes.exceptionOrNull()?.message
                    ?: "Failed to load analytics"
                _uiState.value = AnalyticsUiState.Error(msg)
            }
        }
    }
}

sealed interface AnalyticsUiState {
    object Loading : AnalyticsUiState
    object Content : AnalyticsUiState
    data class Error(val message: String) : AnalyticsUiState
}
