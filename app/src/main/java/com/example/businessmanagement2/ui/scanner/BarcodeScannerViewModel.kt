package com.example.businessmanagement2.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.repository.BusinessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BarcodeScannerViewModel @Inject constructor(
    private val productDao: ProductDao,
    private val businessRepository: BusinessRepository
) : ViewModel() {

    val activeBusiness = businessRepository.activeBusinessFlow
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = null)

    private val _scanResult = MutableStateFlow<ScanResult>(ScanResult.Idle)
    val scanResult: StateFlow<ScanResult> = _scanResult.asStateFlow()

    private var lastScannedCode: String? = null
    private var lastScanTime: Long = 0

    fun onBarcodeDetected(rawValue: String) {
        val now = System.currentTimeMillis()
        if (rawValue == lastScannedCode && now - lastScanTime < 2000) {
            return
        }
        lastScannedCode = rawValue
        lastScanTime = now

        viewModelScope.launch {
            _scanResult.value = ScanResult.Loading
            try {
                val business = businessRepository.activeBusinessFlow.filterNotNull().first()
                val product = productDao.getProductByBarcode(business.id, rawValue)
                if (product != null) {
                    _scanResult.value = ScanResult.ProductFound(product)
                } else {
                    _scanResult.value = ScanResult.ProductNotFound(rawValue)
                }
            } catch (e: Exception) {
                _scanResult.value = ScanResult.Error("Lookup failed: ${e.message}")
            }
        }
    }

    fun resetScan() {
        _scanResult.value = ScanResult.Idle
    }
}

sealed interface ScanResult {
    object Idle : ScanResult
    object Loading : ScanResult
    data class ProductFound(val product: ProductEntity) : ScanResult
    data class ProductNotFound(val barcode: String) : ScanResult
    data class Error(val message: String) : ScanResult
}
