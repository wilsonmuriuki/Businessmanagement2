package com.example.businessmanagement2.ui.employee

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.remote.InvitationDto
import com.example.businessmanagement2.data.remote.TeamMemberDto
import com.example.businessmanagement2.data.repository.BusinessRepository
import com.example.businessmanagement2.data.repository.EmployeeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EmployeeViewModel @Inject constructor(
    private val employeeRepository: EmployeeRepository,
    private val businessRepository: BusinessRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    private val _members = MutableStateFlow<List<TeamMemberDto>>(emptyList())
    val members: StateFlow<List<TeamMemberDto>> = _members.asStateFlow()

    private val _invitations = MutableStateFlow<List<InvitationDto>>(emptyList())
    val invitations: StateFlow<List<InvitationDto>> = _invitations.asStateFlow()

    private val _uiState = MutableStateFlow<EmployeeUiState>(EmployeeUiState.Idle)
    val uiState: StateFlow<EmployeeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            activeBusiness.collect { business ->
                if (business != null) {
                    loadTeamData(business.id)
                }
            }
        }
    }

    fun loadTeamData(businessId: String) {
        viewModelScope.launch {
            _uiState.value = EmployeeUiState.Loading
            val memRes = employeeRepository.getMembers(businessId)
            val invRes = employeeRepository.getInvitations(businessId)
            if (memRes.isSuccess && invRes.isSuccess) {
                _members.value = memRes.getOrNull() ?: emptyList()
                _invitations.value = invRes.getOrNull() ?: emptyList()
                _uiState.value = EmployeeUiState.Success
            } else {
                _uiState.value = EmployeeUiState.Error("Failed to load team data")
            }
        }
    }

    fun createInvitation(email: String, permissions: Map<String, Boolean>) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = EmployeeUiState.Loading
            val result = employeeRepository.createInvitation(businessId, email, permissions)
            if (result.isSuccess) {
                val token = result.getOrNull()
                _uiState.value = EmployeeUiState.InvitationCreated(token)
                loadTeamData(businessId)
            } else {
                _uiState.value = EmployeeUiState.Error(result.exceptionOrNull()?.message ?: "Failed to invite employee")
            }
        }
    }

    fun revokeInvitation(invitationId: String) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = EmployeeUiState.Loading
            val result = employeeRepository.revokeInvitation(businessId, invitationId)
            if (result.isSuccess) {
                loadTeamData(businessId)
            } else {
                _uiState.value = EmployeeUiState.Error("Failed to revoke invitation")
            }
        }
    }

    fun acceptInvitation(token: String, onAccepted: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = EmployeeUiState.Loading
            val result = employeeRepository.acceptInvitation(token)
            if (result.isSuccess) {
                businessRepository.fetchAndSyncUserBusinesses()
                onAccepted()
            } else {
                _uiState.value = EmployeeUiState.Error(result.exceptionOrNull()?.message ?: "Failed to accept invitation")
            }
        }
    }

    fun updateMember(targetUserId: String, status: String?, permissions: Map<String, Boolean>?) {
        val businessId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = EmployeeUiState.Loading
            val result = employeeRepository.updateMember(businessId, targetUserId, status, permissions)
            if (result.isSuccess) {
                loadTeamData(businessId)
            } else {
                _uiState.value = EmployeeUiState.Error("Failed to update member")
            }
        }
    }
}

sealed interface EmployeeUiState {
    object Idle : EmployeeUiState
    object Loading : EmployeeUiState
    object Success : EmployeeUiState
    data class InvitationCreated(val devToken: String?) : EmployeeUiState
    data class Error(val message: String) : EmployeeUiState
}
