package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.InventoryPart
import com.example.data.PurchaseOrder
import com.example.data.ReceiptImageUtils
import com.example.data.Supplier
import com.example.data.SupplierPayment
import com.example.data.formatLek
import com.example.data.formatTimestampLabel
import com.example.ui.components.FilterPillChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal class ReceiptPhotoHelper(
    val onPickGallery: () -> Unit,
    val onCaptureCamera: () -> Unit
)

@Composable
internal fun rememberReceiptPhotoHelper(
    context: Context,
    onCompressingChange: (Boolean) -> Unit,
    onResult: (Result<String>) -> Unit
): ReceiptPhotoHelper {
    val scope = rememberCoroutineScope()
    val currentOnCompressing by rememberUpdatedState(onCompressingChange)
    val currentOnResult by rememberUpdatedState(onResult)
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun processUri(uri: Uri?, tempFileToDelete: File? = null) {
        if (uri == null) {
            tempFileToDelete?.delete()
            return
        }
        currentOnCompressing(true)
        scope.launch {
            val res = ReceiptImageUtils.compressUriToBase64(context, uri)
            tempFileToDelete?.delete()
            currentOnCompressing(false)
            currentOnResult(res)
        }
    }

    val getContentFallback = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        processUri(uri)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        processUri(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null && file.exists() && file.length() > 0L) {
            val uri = runCatching { ReceiptImageUtils.uriForFile(context, file) }.getOrNull()
            processUri(uri, tempFileToDelete = file)
        } else {
            file?.delete()
        }
    }

    fun launchCameraNow() {
        runCatching {
            val file = ReceiptImageUtils.createTempCameraFile(context)
            val uri = ReceiptImageUtils.uriForFile(context, file)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            pendingCameraFile?.delete()
            pendingCameraFile = null
            currentOnResult(Result.failure(err))
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraNow()
        } else {
            currentOnResult(Result.failure(IllegalStateException("Leja e kamerës u refuzua.")))
        }
    }

    return remember(context) {
        ReceiptPhotoHelper(
            onPickGallery = {
                try {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: ActivityNotFoundException) {
                    runCatching { getContentFallback.launch("image/*") }
                        .onFailure { currentOnResult(Result.failure(it)) }
                } catch (_: Exception) {
                    runCatching { getContentFallback.launch("image/*") }
                        .onFailure { currentOnResult(Result.failure(it)) }
                }
            },
            onCaptureCamera = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) launchCameraNow()
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        )
    }
}

@Composable
fun SupplierPaymentDialog(
    supplier: Supplier,
    inventory: List<InventoryPart>,
    supplierOrders: List<PurchaseOrder> = emptyList(),
    initialOrder: PurchaseOrder? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        amountLek: Long,
        relatedPartName: String,
        relatedOrderId: String,
        note: String,
        receiptBase64: String
    ) -> Unit
) {
    val context = LocalContext.current

    val defaultAmount = initialOrder?.totalCostLek?.coerceIn(1L, supplier.debtLek.coerceAtLeast(1L))
        ?: supplier.debtLek
    var amountText by remember(supplier.id, initialOrder?.id) { mutableStateOf(defaultAmount.toString()) }
    var selectedOrderId by remember(supplier.id, initialOrder?.id) { mutableStateOf(initialOrder?.id ?: "") }
    var selectedPartName by remember(supplier.id, initialOrder?.id) { mutableStateOf(initialOrder?.partName ?: "") }
    var note by remember(supplier.id, initialOrder?.id) {
        mutableStateOf(if (initialOrder != null) "Porosia ${initialOrder.poCode}" else "")
    }
    var receiptBase64 by remember { mutableStateOf("") }
    var isCompressing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewBitmap by produceState<Bitmap?>(initialValue = null, key1 = receiptBase64) {
        value = if (receiptBase64.isNotBlank()) {
            withContext(Dispatchers.IO) {
                ReceiptImageUtils.decodeBase64ToBitmap(receiptBase64)
            }
        } else null
    }

    val photoHelper = rememberReceiptPhotoHelper(
        context = context,
        onCompressingChange = { isCompressing = it },
        onResult = { res ->
            res.onSuccess { b64 ->
                errorText = null
                receiptBase64 = b64
            }.onFailure { err ->
                errorText = err.localizedMessage ?: "Fotoja e mandatit nuk mund të ngarkohej."
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                "Pagesë ndaj furnitorit",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(supplier.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                Text(
                    "Detyrimi aktual: ${formatLek(supplier.debtLek)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AmberGold
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Shuma e pagesës (L)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = paymentFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_payment_amount_input")
                )

                OutlinedButton(
                    onClick = { amountText = supplier.debtLek.toString() },
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, StrongBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Shlyej të plotë (${formatLek(supplier.debtLek)})", color = InkPrimary)
                }

                if (supplierOrders.isNotEmpty()) {
                    Text(
                        "Lidhe me një porosi (opsional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterPillChip(
                            label = "Asnjë porosi",
                            selected = selectedOrderId.isEmpty(),
                            onClick = { selectedOrderId = "" }
                        )
                        supplierOrders.forEach { order ->
                            FilterPillChip(
                                label = "${order.poCode} · ${order.partName.take(14)}",
                                selected = selectedOrderId == order.id,
                                onClick = {
                                    selectedOrderId = order.id
                                    selectedPartName = order.partName
                                    if (order.totalCostLek in 1L..supplier.debtLek) {
                                        amountText = order.totalCostLek.toString()
                                    }
                                    if (note.isBlank() || note.startsWith("Porosia PO-")) {
                                        note = "Porosia ${order.poCode}"
                                    }
                                }
                            )
                        }
                    }
                }

                if (inventory.isNotEmpty()) {
                    Text(
                        "Lidhe me një pjesë (opsional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterPillChip(
                            label = "Përgjithshme",
                            selected = selectedPartName.isEmpty(),
                            onClick = { selectedPartName = "" }
                        )
                        inventory.forEach { part ->
                            FilterPillChip(
                                label = part.name.take(22),
                                selected = selectedPartName == part.name,
                                onClick = { selectedPartName = part.name }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Shënim / Nr. fature (opsional)") },
                    placeholder = { Text("p.sh. Fatura #123 · Bankë", color = InkMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = paymentFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_payment_note_input")
                )

                HorizontalDivider(color = SubtleBorder)

                Text("Mandati i pagesës (me foto)", style = MaterialTheme.typography.labelMedium, color = InkSecondary)

                val bmp = previewBitmap
                if (isCompressing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = InkPrimary)
                        Text("Duke përgatitur foton e mandatit...", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                } else if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, StrongBorder, RoundedCornerShape(14.dp))
                            .background(SoftPillBg)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Pamja e mandatit të zgjedhur",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = photoHelper.onPickGallery,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, StrongBorder),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galeria", color = InkPrimary)
                        }
                        OutlinedButton(
                            onClick = { receiptBase64 = "" },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, CoralRed.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoralRed)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hiq", color = CoralRed)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = photoHelper.onPickGallery,
                            border = BorderStroke(1.dp, InkPrimary),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("upload_receipt_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galeria", color = InkPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = photoHelper.onCaptureCamera,
                            border = BorderStroke(1.dp, InkPrimary),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("capture_receipt_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kamera", color = InkPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                if (errorText != null) {
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (amount in 1L..supplier.debtLek) {
                        onConfirm(amount, selectedPartName, selectedOrderId, note, receiptBase64)
                    } else {
                        errorText = "Vendosni një shumë midis 1 dhe ${formatLek(supplier.debtLek)}."
                    }
                },
                enabled = !isCompressing,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier.testTag("supplier_payment_confirm_button")
            ) {
                Text("Konfirmo pagesën")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anulo", color = InkSecondary) }
        }
    )
}

@Composable
fun ReceiptViewerDialog(
    payment: SupplierPayment,
    linkedPoCode: String? = null,
    onDismiss: () -> Unit,
    onUpdateReceipt: (note: String, receiptBase64: String, relatedPartName: String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current

    var currentReceipt by remember(payment) { mutableStateOf(payment.receiptBase64) }
    var note by remember(payment) { mutableStateOf(payment.note) }
    var isCompressing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val receiptBitmap by produceState<Bitmap?>(initialValue = null, key1 = currentReceipt) {
        value = if (currentReceipt.isNotBlank()) {
            withContext(Dispatchers.IO) {
                ReceiptImageUtils.decodeBase64ToBitmap(currentReceipt)
            }
        } else null
    }

    val photoHelper = rememberReceiptPhotoHelper(
        context = context,
        onCompressingChange = { isCompressing = it },
        onResult = { res ->
            res.onSuccess { b64 ->
                errorText = null
                currentReceipt = b64
                onUpdateReceipt(note, b64, payment.relatedPartName)
            }.onFailure { err ->
                errorText = err.localizedMessage ?: "Fotoja e mandatit nuk mund të ngarkohej."
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(payment.supplierName, style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
                Text(
                    formatTimestampLabel(payment.createdAt, payment.dateBucket),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shuma e paguar", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    Text(formatLek(payment.amountLek), style = MaterialTheme.typography.headlineSmall, color = EmeraldGreen)
                }

                if (!linkedPoCode.isNullOrBlank()) {
                    Text(
                        "Porosia: $linkedPoCode",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricBlueBright
                    )
                }

                if (payment.relatedPartName.isNotBlank()) {
                    Text("Pjesa: ${payment.relatedPartName}", style = MaterialTheme.typography.bodyMedium, color = ElectricBlueBright)
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Shënim / Nr. fature") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = paymentFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                val bmp = receiptBitmap
                if (isCompressing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = InkPrimary)
                        Text("Duke ruajtur foton...", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                } else if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Mandati i pagesës",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SoftPillBg)
                            .border(1.dp, StrongBorder, RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SoftPillBg)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(14.dp))
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Nuk ka foto mandati të bashkëngjitur.", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = photoHelper.onPickGallery,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, InkPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("replace_receipt_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeria", color = InkPrimary)
                    }
                    OutlinedButton(
                        onClick = photoHelper.onCaptureCamera,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, InkPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("replace_receipt_camera_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kamera", color = InkPrimary)
                    }
                }

                if (errorText != null) {
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onUpdateReceipt(note, currentReceipt, payment.relatedPartName)
                    onDismiss()
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite)
            ) {
                Text("Ruaj")
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text("Fshi", color = CoralRed)
            }
        }
    )
}

@Composable
private fun paymentFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SoftPillBg,
    unfocusedContainerColor = SoftPillBg,
    focusedBorderColor = InkPrimary,
    unfocusedBorderColor = SubtleBorder,
    focusedTextColor = InkPrimary,
    unfocusedTextColor = InkPrimary,
    focusedLabelColor = InkPrimary,
    unfocusedLabelColor = InkSecondary
)
