package com.example.businessmanagement2.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import com.google.mlkit.vision.barcode.BarcodeScanning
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

    LaunchedEffect(Unit) {
        Log.d(TAG, "Entering BarcodeScannerScreen (mode=$scannerMode)")
    }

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
            Log.d(TAG, "Requesting CAMERA permission...")
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var cameraControl: CameraControl? by remember { mutableStateOf(null) }
    var manualBarcodeInput by remember { mutableStateOf("") }
    var showManualInput by remember { mutableStateOf(false) }

    val charcoalCard = Color(0xFF1A1D24)
    val emeraldAccent = Color(0xFF10B981)

    LaunchedEffect(scanResult) {
        when (val result = scanResult) {
            is ScanResult.ProductFound -> {
                Log.d(TAG, "Barcode scan match found: product=${result.product.name}")
                if (scannerMode == "PICK_BARCODE") {
                    result.product.barcode?.let { onBarcodePicked(it) }
                } else {
                    onProductFoundForPos(result.product)
                }
                viewModel.resetScan()
            }
            is ScanResult.ProductNotFound -> {
                Log.d(TAG, "Barcode scan no match for code=${result.barcode}")
                if (scannerMode == "PICK_BARCODE") {
                    onBarcodePicked(result.barcode)
                } else {
                    onProductNotFoundForPos(result.barcode)
                }
                viewModel.resetScan()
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
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }

                                val barcodeScanner = BarcodeScanning.getClient()
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setTargetResolution(Size(1280, 720))
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                val cameraExecutor = Executors.newSingleThreadExecutor()
                                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null) {
                                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                        barcodeScanner.process(image)
                                            .addOnSuccessListener { barcodes ->
                                                for (barcode in barcodes) {
                                                    barcode.rawValue?.let { code ->
                                                        Log.d(TAG, "Detected barcode via camera feed: $code")
                                                        viewModel.onBarcodeDetected(code)
                                                        break
                                                    }
                                                }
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
                                Log.d(TAG, "Camera bound to lifecycle successfully")
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to bind camera to lifecycle: ${e.message}", e)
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
                    Text("Ruvo Barcode Scanner", style = MaterialTheme.typography.titleMedium, color = Color.White)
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

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showManualInput = true },
                        colors = ButtonDefaults.buttonColors(containerColor = charcoalCard)
                    ) {
                        Text("Manual Entry", color = Color.White)
                    }
                    Button(
                        onClick = {
                            // Test/Simulate Barcode for Emulator testing
                            Log.d(TAG, "Simulating barcode scan: 613000000001")
                            viewModel.onBarcodeDetected("613000000001")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = emeraldAccent)
                    ) {
                        Text("Simulate Scan", color = Color.White)
                    }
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
