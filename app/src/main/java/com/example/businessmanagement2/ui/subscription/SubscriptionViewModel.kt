package com.example.businessmanagement2.ui.subscription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.remote.SubscriptionStatusDto
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.SubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val businessRepository: BusinessRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    private val _subscriptionStatus = MutableStateFlow<SubscriptionStatusDto?>(null)
    val subscriptionStatus: StateFlow<SubscriptionStatusDto?> = _subscriptionStatus.asStateFlow()

    private val _uiState = MutableStateFlow<SubscriptionUiState>(SubscriptionUiState.Loading)
    val uiState: StateFlow<SubscriptionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            activeBusiness.collect { business ->
                if (business != null) {
                    loadSubscription(business.id)
                }
            }
        }
    }

    fun loadSubscription(businessId: String? = activeBusiness.value?.id) {
        val targetId = businessId ?: activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = SubscriptionUiState.Loading
            val result = subscriptionRepository.getSubscriptionStatus(targetId)
            if (result.isSuccess) {
                _subscriptionStatus.value = result.getOrNull()
                _uiState.value = SubscriptionUiState.Content
            } else {
                val err = result.exceptionOrNull()?.message
                _uiState.value = SubscriptionUiState.Error(err ?: "Failed to load subscription")
            }
        }
    }

    fun renew(phoneNumber: String) {
        val targetId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = SubscriptionUiState.Loading
            val result = subscriptionRepository.renewSubscription(phoneNumber, targetId)
            if (result.isSuccess) {
                _uiState.value = SubscriptionUiState.Success("STK Push initiated successfully!")
                loadSubscription(targetId)
            } else {
                _uiState.value = SubscriptionUiState.Error(result.exceptionOrNull()?.message ?: "Renewal failed")
            }
        }
    }
}

sealed interface SubscriptionUiState {
    object Loading : SubscriptionUiState
    object Content : SubscriptionUiState
    object Expired : SubscriptionUiState
    data class Success(val message: String) : SubscriptionUiState
    data class Error(val message: String) : SubscriptionUiState
}
