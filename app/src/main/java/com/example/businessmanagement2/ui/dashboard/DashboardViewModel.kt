package com.example.businessmanagement2.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.remote.DashboardDto
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.DashboardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
    private val businessRepository: BusinessRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboard()
        viewModelScope.launch {
            activeBusiness.collect {
                loadDashboard()
            }
        }
    }

    fun loadDashboard() {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading
            val result = dashboardRepository.getDashboard()
            if (result.isSuccess) {
                _uiState.value = DashboardUiState.Content(result.getOrNull()!!)
            } else {
                _uiState.value = DashboardUiState.Error(result.exceptionOrNull()?.message ?: "Failed to load dashboard")
            }
        }
    }

    fun retrySync() {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading
            val bId = activeBusiness.value?.id
            if (bId != null) {
                try {
                    dashboardRepository.syncNow(bId)
                } catch (ignored: Exception) {}
            }
            loadDashboard()
        }
    }
}

sealed interface DashboardUiState {
    object Loading : DashboardUiState
    data class Content(val dashboard: DashboardDto) : DashboardUiState
    data class Error(val message: String) : DashboardUiState
}
