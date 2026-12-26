package com.example.businessmanagement2.ui.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.local.entity.BusinessEntity
import com.example.businessmanagement2.data.repository.BusinessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BusinessWorkspaceState {
    object Loading : BusinessWorkspaceState
    data class HasBusiness(val businesses: List<BusinessEntity>) : BusinessWorkspaceState
    object NoBusiness : BusinessWorkspaceState
}

@HiltViewModel
class BusinessViewModel @Inject constructor(
    private val businessRepository: BusinessRepository
) : ViewModel() {

    val activeBusiness: StateFlow<BusinessEntity?> = businessRepository.activeBusinessFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val allBusinesses: StateFlow<List<BusinessEntity>> = businessRepository.allBusinessesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _loadState = MutableStateFlow<BusinessLoadState>(BusinessLoadState.Loading)
    val loadState: StateFlow<BusinessLoadState> = _loadState.asStateFlow()

    val workspaceState: StateFlow<BusinessWorkspaceState> = combine(
        allBusinesses,
        _loadState
    ) { businesses, state ->
        when {
            state is BusinessLoadState.Loading || state is BusinessLoadState.Idle -> BusinessWorkspaceState.Loading
            businesses.isNotEmpty() -> BusinessWorkspaceState.HasBusiness(businesses)
            state is BusinessLoadState.Success && businesses.isEmpty() -> BusinessWorkspaceState.NoBusiness
            else -> BusinessWorkspaceState.Loading
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BusinessWorkspaceState.Loading
    )

    private val _createState = MutableStateFlow<BusinessCreateState>(BusinessCreateState.Idle)
    val createState: StateFlow<BusinessCreateState> = _createState.asStateFlow()

    private val _updateState = MutableStateFlow<BusinessUpdateState>(BusinessUpdateState.Idle)
    val updateState: StateFlow<BusinessUpdateState> = _updateState.asStateFlow()

    private val _events = Channel<BusinessEvent>(Channel.BUFFERED)
    val events: Flow<BusinessEvent> = _events.receiveAsFlow()

    init {
        loadBusinesses()
    }

    fun loadBusinesses() {
        viewModelScope.launch {
            _loadState.value = BusinessLoadState.Loading
            val result = businessRepository.fetchAndSyncUserBusinesses()
            if (result.isSuccess) {
                _loadState.value = BusinessLoadState.Success
            } else {
                _loadState.value = BusinessLoadState.Error(result.exceptionOrNull()?.message ?: "Failed to load businesses")
            }
        }
    }

    fun createBusiness(
        name: String,
        businessType: String,
        location: String,
        contactPhone: String,
        currencyCode: String = "KES"
    ) {
        viewModelScope.launch {
            _createState.value = BusinessCreateState.Loading
            val result = businessRepository.createBusiness(name, businessType, location, contactPhone, currencyCode)
            if (result.isSuccess) {
                _createState.value = BusinessCreateState.Success
                _events.send(BusinessEvent.ShowToast("The new shop has been added"))
                loadBusinesses()
            } else {
                val err = result.exceptionOrNull()?.message ?: "Failed to create business"
                _createState.value = BusinessCreateState.Error(err)
            }
        }
    }

    fun updateBusiness(
        businessId: String,
        name: String?,
        businessType: String?,
        location: String?,
        contactPhone: String?,
        currencyCode: String?
    ) {
        viewModelScope.launch {
            _updateState.value = BusinessUpdateState.Loading
            val result = businessRepository.updateBusiness(businessId, name, businessType, location, contactPhone, currencyCode)
            if (result.isSuccess) {
                _updateState.value = BusinessUpdateState.Success
                _events.send(BusinessEvent.ShowToast("Shop profile updated"))
                loadBusinesses()
            } else {
                val err = result.exceptionOrNull()?.message ?: "Failed to update business"
                _updateState.value = BusinessUpdateState.Error(err)
            }
        }
    }

    fun updateMpesaSettings(businessId: String, storeNumber: String, tillNumber: String) {
        viewModelScope.launch {
            _updateState.value = BusinessUpdateState.Loading
            val result = businessRepository.updateMpesaSettings(businessId, storeNumber, tillNumber)
            if (result.isSuccess) {
                _updateState.value = BusinessUpdateState.Success
                _events.send(BusinessEvent.ShowToast("M-Pesa settings updated (Pending Approval)"))
                loadBusinesses()
            } else {
                val err = result.exceptionOrNull()?.message ?: "Failed to update M-Pesa settings"
                _updateState.value = BusinessUpdateState.Error(err)
            }
        }
    }

    fun switchBusiness(businessId: String) {
        viewModelScope.launch {
            businessRepository.switchActiveBusiness(businessId)
        }
    }

    fun resetCreateState() {
        _createState.value = BusinessCreateState.Idle
    }

    fun resetUpdateState() {
        _updateState.value = BusinessUpdateState.Idle
    }
}

sealed interface BusinessLoadState {
    object Idle : BusinessLoadState
    object Loading : BusinessLoadState
    object Success : BusinessLoadState
    data class Error(val message: String) : BusinessLoadState
}

sealed interface BusinessCreateState {
    object Idle : BusinessCreateState
    object Loading : BusinessCreateState
    object Success : BusinessCreateState
    data class Error(val message: String) : BusinessCreateState
}

sealed interface BusinessUpdateState {
    object Idle : BusinessUpdateState
    object Loading : BusinessUpdateState
    object Success : BusinessUpdateState
    data class Error(val message: String) : BusinessUpdateState
}

sealed interface BusinessEvent {
    data class ShowToast(val message: String) : BusinessEvent
}
