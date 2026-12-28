package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.FilterPillChip
import com.example.ui.theme.CoralRed
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Extracts likely 17-character vehicle VINs from raw OCR text.
 * Standard VINs exclude I, O, Q; common OCR misreads are normalized safely.
 */
object VinExtractor {
    private val rawTokenRegex = Regex("[A-Z0-9]{15,20}")

    fun extractCandidates(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val results = linkedSetOf<String>()

        // Normalize text line-by-line (also join tightly spaced segments like "WVW ZZZ ...")
        val lines = rawText.uppercase()
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (line in lines) {
            val cleanedLine = line
                .replace("VIN", " ")
                .replace("SHASIA", " ")
                .replace("NR.", " ")
                .replace(Regex("[^A-Z0-9 ]"), " ")
                .trim()

            // Try direct tokens and collapsed line
            val candidates = mutableListOf<String>()
            rawTokenRegex.findAll(cleanedLine.replace(" ", "")).forEach { match ->
                candidates.add(match.value)
            }
            cleanedLine.split(Regex("\\s+")).forEach { word ->
                if (word.length in 15..20) candidates.add(word)
            }

            for (raw in candidates) {
                val normalized = raw
                    .replace('O', '0')
                    .replace('Q', '0')
                    .replace('I', '1')

                when {
                    normalized.length == 17 -> results.add(normalized)
                    normalized.length > 17 -> {
                        // Slide a 17-char window preferring windows that contain digits & letters
                        for (start in 0..(normalized.length - 17)) {
                            val sub = normalized.substring(start, start + 17)
                            if (looksLikeVin(sub)) {
                                results.add(sub)
                            }
                        }
                    }
                    normalized.length in 15..16 && looksLikePartialVin(normalized) -> {
                        results.add(normalized)
                    }
                }
            }
        }

        // Prioritize exact 17-character matches with valid VIN characters
        return results
            .sortedByDescending { scoreVin(it) }
            .take(5)
    }

    private fun looksLikeVin(s: String): Boolean {
        if (s.length != 17) return false
        val digits = s.count(Char::isDigit)
        val letters = s.count(Char::isLetter)
        return digits >= 4 && letters >= 3
    }

    private fun looksLikePartialVin(s: String): Boolean {
        val digits = s.count(Char::isDigit)
        val letters = s.count(Char::isLetter)
        return digits >= 4 && letters >= 3
    }

    private fun scoreVin(s: String): Int {
        var score = 0
        if (s.length == 17) score += 100
        if (s.takeLast(6).all(Char::isDigit)) score += 30
        if (s.count(Char::isDigit) in 5..12) score += 20
        return score
    }

    suspend fun recognizeFromUri(context: Context, uri: Uri): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val image = InputImage.fromFilePath(context, uri)
                processImage(image)
            }
        }

    suspend fun recognizeFromBitmap(bitmap: Bitmap): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val image = InputImage.fromBitmap(bitmap, 0)
                processImage(image)
            }
        }

    private suspend fun processImage(image: InputImage): List<String> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val result = recognizer.process(image).await()
            val exact = extractCandidates(result.text)
            if (exact.isNotEmpty()) {
                exact
            } else {
                result.text.uppercase()
                    .replace(Regex("[^A-Z0-9\\n ]"), "")
                    .lines()
                    .map { it.replace(" ", "") }
                    .filter { it.length >= 10 && it.any(Char::isDigit) && it.any(Char::isLetter) }
                    .distinct()
                    .take(4)
            }
        } finally {
            recognizer.close()
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun VinScannerOverlay(
    onVinDetected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var detectedCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Zero-permission Android Photo Picker for scanning VIN from existing or freshly taken photo
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            paused = true
            isProcessingPhoto = true
            statusMessage = null
            scope.launch {
                val res = VinExtractor.recognizeFromUri(context, uri)
                isProcessingPhoto = false
                res.onSuccess { list ->
                    if (list.isEmpty()) {
                        statusMessage = "Nuk u gjet kod VIN në këtë foto. Provoni një foto më të qartë."
                        paused = false
                    } else if (list.size == 1 && list.first().length == 17) {
                        onVinDetected(list.first())
                    } else {
                        detectedCandidates = list
                        statusMessage = "Zgjidhni kodin VIN të njohur:"
                    }
                }.onFailure {
                    statusMessage = "Skanimi i fotos dështoi. Provoni përsëri."
                    paused = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("vin_scanner_overlay")
    ) {
        if (hasCameraPermission) {
            val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
            val textRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

            DisposableEffect(Unit) {
                onDispose {
                    textRecognizer.close()
                    cameraExecutor.shutdown()
                }
            }

            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null && !paused && !isProcessingPhoto) {
                                val image = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                textRecognizer.process(image)
                                    .addOnSuccessListener { visionText ->
                                        val vins = VinExtractor.extractCandidates(visionText.text)
                                        val exact = vins.firstOrNull { it.length == 17 }
                                        if (exact != null && !paused) {
                                            paused = true
                                            onVinDetected(exact)
                                        } else if (vins.isNotEmpty() && detectedCandidates.isEmpty()) {
                                            detectedCandidates = vins
                                        }
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            } else {
                                imageProxy.close()
                            }
                        }
                        runCatching {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // Wide rectangular VIN viewfinder reticle
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(2.5.dp, if (detectedCandidates.isNotEmpty()) EmeraldGreen else PureWhite, RoundedCornerShape(18.dp))
            )
        } else {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = PureWhite,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Skanimi i VIN-it",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = "Lejoni kamerën për skanim të drejtpërdrejtë ose zgjidhni një foto të lejes së qarkullimit / shasisë nga galeria.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Lejo kamerën")
                    }
                }
            }
        }

        // Top close button + title pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xCC111318)
            ) {
                Text(
                    text = "Skano VIN nga foto / kamera",
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xDDFFFFFF))
                    .testTag("close_vin_scanner_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Mbyll skanerin VIN",
                    tint = InkPrimary
                )
            }
        }

        // Bottom controls: detected candidate chips + zero-permission gallery photo picker button
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isProcessingPhoto) {
                Surface(shape = RoundedCornerShape(20.dp), color = PureWhite) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = InkPrimary)
                        Text("Duke lexuar tekstin e VIN-it...", color = InkPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            statusMessage?.let { msg ->
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD111318)) {
                    Text(
                        text = msg,
                        color = if (detectedCandidates.isEmpty()) Color(0xFFFFB4B4) else PureWhite,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (detectedCandidates.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    detectedCandidates.forEach { vin ->
                        Surface(
                            onClick = { onVinDetected(vin) },
                            shape = RoundedCornerShape(18.dp),
                            color = PureWhite,
                            border = BorderStroke(1.5.dp, EmeraldGreen),
                            modifier = Modifier.testTag("vin_candidate_chip")
                        ) {
                            Text(
                                text = vin,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            if (hasCameraPermission && detectedCandidates.isEmpty() && !isProcessingPhoto) {
                Text(
                    text = "Drejtoni kornizën te numri i shasisë (VIN 17 karaktere)",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xAA111318))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, PureWhite),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = PureWhite,
                    contentColor = InkPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pick_vin_photo_button")
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ngarko foto me VIN nga galeria", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
