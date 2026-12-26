package com.example.businessmanagement2.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

private const val TAG = "RuvoScan"

@Composable
fun BarcodeScannerScreen(
    scannerMode: String = "POS_LOOKUP",
    viewModel: BarcodeScannerViewModel = hiltViewModel(),
    onProductFoundForPos: (ProductEntity) -> Unit = {},
    onProductNotFoundForPos: (String) -> Unit = {},
    onBarcodePicked: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scanResult by viewModel.scanResult.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        Log.d(TAG, "Camera permission result: granted=$granted")
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var cameraControl: CameraControl? by remember { mutableStateOf(null) }
    var manualBarcodeInput by remember { mutableStateOf("") }
    var showManualInput by remember { mutableStateOf(false) }

    // Diagnostics State
    var showDiagnosticsOverlay by remember { mutableStateOf(true) }
    var framesAnalyzedCount by remember { mutableLongStateOf(0L) }
    var lastFrameInfo by remember { mutableStateOf("0x0 (rot: 0)") }
    var lastDetectedBarcode by remember { mutableStateOf("None") }
    var lastMlKitError by remember { mutableStateOf("None") }
    var cameraBindError by remember { mutableStateOf("None") }
    var lastLookupStatus by remember { mutableStateOf("Idle") }

    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    LaunchedEffect(scanResult) {
        when (val result = scanResult) {
            is ScanResult.ProductFound -> {
                lastLookupStatus = "Found: ${result.product.name}"
                if (scannerMode == "PICK_BARCODE") {
                    result.product.barcode?.let { onBarcodePicked(it) }
                } else {
                    onProductFoundForPos(result.product)
                }
                viewModel.resetScan()
            }
            is ScanResult.ProductNotFound -> {
                lastLookupStatus = "NotFound: ${result.barcode}"
                if (scannerMode == "PICK_BARCODE") {
                    onBarcodePicked(result.barcode)
                } else {
                    onProductNotFoundForPos(result.barcode)
                }
                viewModel.resetScan()
            }
            is ScanResult.Error -> {
                lastLookupStatus = "Error: ${result.message}"
            }
            else -> {}
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Camera permission is required to scan barcodes.", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                    Text("Grant Permission")
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = { showManualInput = true }) {
                    Text("Enter Barcode Manually", color = emeraldAccent)
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        previewView.setOnTouchListener { view, event ->
                            if (event.action == MotionEvent.ACTION_DOWN && cameraControl != null) {
                                val factory = previewView.meteringPointFactory
                                val point = factory.createPoint(event.x, event.y)
                                val action = FocusMeteringAction.Builder(point).build()
                                cameraControl?.startFocusAndMetering(action)
                                view.performClick()
                                true
                            } else {
                                false
                            }
                        }

                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }

                                // Restricted Barcode Formats for maximum reliability
                                val options = BarcodeScannerOptions.Builder()
                                    .setBarcodeFormats(
                                        Barcode.FORMAT_EAN_13,
                                        Barcode.FORMAT_EAN_8,
                                        Barcode.FORMAT_UPC_A,
                                        Barcode.FORMAT_UPC_E,
                                        Barcode.FORMAT_CODE_128,
                                        Barcode.FORMAT_QR_CODE
                                    )
                                    .build()

                                val barcodeScanner = BarcodeScanning.getClient(options)
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                val cameraExecutor = Executors.newSingleThreadExecutor()
                                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    framesAnalyzedCount++
                                    lastFrameInfo = "${imageProxy.width}x${imageProxy.height} (rot: ${imageProxy.imageInfo.rotationDegrees})"

                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null) {
                                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                        barcodeScanner.process(image)
                                            .addOnSuccessListener { barcodes ->
                                                for (barcode in barcodes) {
                                                    barcode.rawValue?.let { code ->
                                                        Log.d(TAG, "Detected barcode: $code")
                                                        lastDetectedBarcode = code
                                                        viewModel.onBarcodeDetected(code)
                                                        break
                                                    }
                                                }
                                            }
                                            .addOnFailureListener { ex ->
                                                Log.e(TAG, "ML Kit scan error: ${ex.message}", ex)
                                                lastMlKitError = ex.message ?: "Unknown ML Kit error"
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    } else {
                                        imageProxy.close()
                                    }
                                }

                                cameraProvider.unbindAll()
                                val camera = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                                cameraControl = camera.cameraControl
                                cameraBindError = "None"
                                Log.d(TAG, "Camera bound successfully")
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to bind camera: ${e.message}", e)
                                cameraBindError = e.message ?: "Camera bind failed"
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top Bar Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text("Ruvo Scanner", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Row {
                        IconButton(onClick = { showDiagnosticsOverlay = !showDiagnosticsOverlay }) {
                            Icon(Icons.Default.BugReport, contentDescription = "Toggle Diagnostics", tint = if (showDiagnosticsOverlay) emeraldAccent else Color.Gray)
                        }
                        IconButton(onClick = {
                            torchEnabled = !torchEnabled
                            cameraControl?.enableTorch(torchEnabled)
                        }) {
                            Icon(
                                if (torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                contentDescription = "Torch",
                                tint = emeraldAccent
                            )
                        }
                    }
                }

                // Diagnostics Overlay Panel
                if (showDiagnosticsOverlay) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 64.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Diagnostics (v1.0 • versionCode 3)", style = MaterialTheme.typography.labelLarge, color = emeraldAccent)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Frames Analyzed: $framesAnalyzedCount", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Frame Info: $lastFrameInfo", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Last Barcode: $lastDetectedBarcode", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Lookup Status: $lastLookupStatus", style = MaterialTheme.typography.bodySmall, color = if (lastLookupStatus.contains("Error") || lastLookupStatus.contains("NotFound")) Color.Yellow else Color.White)
                            if (lastMlKitError != "None") {
                                Text("MLKit Error: $lastMlKitError", style = MaterialTheme.typography.bodySmall, color = Color.Red)
                            }
                            if (cameraBindError != "None") {
                                Text("Camera Error: $cameraBindError", style = MaterialTheme.typography.bodySmall, color = Color.Red)
                            }
                        }
                    }
                }

                Button(
                    onClick = { showManualInput = true },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = charcoalCard)
                ) {
                    Text("Manual Entry", color = Color.White)
                }
            }
        }

        if (showManualInput) {
            AlertDialog(
                onDismissRequest = { showManualInput = false },
                title = { Text("Enter Barcode / SKU") },
                text = {
                    OutlinedTextField(
                        value = manualBarcodeInput,
                        onValueChange = { manualBarcodeInput = it },
                        label = { Text("Barcode Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        if (manualBarcodeInput.isNotBlank()) {
                            Log.d(TAG, "Submitted manual barcode: ${manualBarcodeInput.trim()}")
                            viewModel.onBarcodeDetected(manualBarcodeInput.trim())
                            showManualInput = false
                        }
                    }) {
                        Text("Submit")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showManualInput = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
