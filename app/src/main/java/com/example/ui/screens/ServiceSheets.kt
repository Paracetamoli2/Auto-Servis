package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.example.data.ConsumedPartSelection
import com.example.data.InventoryPart
import com.example.data.OrderStatus
import com.example.data.PurchaseOrder
import com.example.data.ServiceCategory
import com.example.data.ServiceRecord
import com.example.data.Supplier
import com.example.data.formatLek
import com.example.data.formatNumber
import com.example.data.formatTimestampLabel
import com.example.ui.components.AlbanianLicensePlate
import com.example.ui.components.FilterPillChip
import com.example.ui.components.PaidStatusBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceEditorSheet(
    existingService: ServiceRecord?,
    inventory: List<InventoryPart>,
    suppliers: List<Supplier> = emptyList(),
    scannedVin: String? = null,
    onVinConsumed: () -> Unit = {},
    onScanVinClick: () -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (
        plate: String,
        owner: String,
        model: String,
        vin: String,
        category: ServiceCategory,
        servicesText: String,
        amountLek: Long,
        paid: Boolean,
        mileageKm: Long,
        nextServiceKm: Long,
        nextServiceDate: String,
        consumedParts: List<ConsumedPartSelection>,
        orderSupplier: Supplier?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var plate by remember(existingService) { mutableStateOf(existingService?.plate ?: "") }
    var owner by remember(existingService) { mutableStateOf(existingService?.ownerName ?: "") }
    var model by remember(existingService) { mutableStateOf(existingService?.vehicleModel ?: "") }
    var vin by remember(existingService) { mutableStateOf(existingService?.vin ?: "") }
    var servicesText by remember(existingService) { mutableStateOf(existingService?.servicesText ?: "Vaj & Filtra") }
    var amountText by remember(existingService) { mutableStateOf(existingService?.amountLek?.toString() ?: "") }
    var category by remember(existingService) { mutableStateOf(existingService?.categoryEnum ?: ServiceCategory.VAJ_FILTRA) }
    var paid by remember(existingService) { mutableStateOf(existingService?.paid ?: true) }
    var mileageText by remember(existingService) {
        mutableStateOf(existingService?.mileageKm?.takeIf { it > 0L }?.toString() ?: "")
    }
    var nextKmText by remember(existingService) {
        mutableStateOf(existingService?.nextServiceKm?.takeIf { it > 0L }?.toString() ?: "")
    }
    var nextDateText by remember(existingService) { mutableStateOf(existingService?.nextServiceDate ?: "") }
    val selectedParts = remember(existingService) { mutableStateListOf<ConsumedPartSelection>() }
    var partSearchQuery by remember { mutableStateOf("") }
    var partDropdownExpanded by remember { mutableStateOf(false) }
    var partFieldWidthPx by remember { mutableIntStateOf(0) }
    var pendingPickedPart by remember { mutableStateOf<InventoryPart?>(null) }
    var pendingQtyText by remember { mutableStateOf("1") }
    var selectedOrderSupplier by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isScanningVinPhoto by remember { mutableStateOf(false) }
    var vinCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var vinStatusText by remember { mutableStateOf<String?>(null) }

    val density = LocalDensity.current

    val filteredParts = remember(partSearchQuery, inventory) {
        val q = partSearchQuery.trim().lowercase()
        val base = if (q.isEmpty()) inventory else inventory.filter {
            it.name.lowercase().contains(q) ||
                it.oemCode.lowercase().contains(q) ||
                it.categoryEnum.label.lowercase().contains(q)
        }
        base.sortedWith(compareByDescending<InventoryPart> { it.quantity > 0L }.thenBy { it.name.lowercase() })
    }

    fun addOrMergePart(selection: ConsumedPartSelection) {
        val existingIdx = selectedParts.indexOfFirst { existing ->
            if (existing.resolvedPartId.isNotBlank() && selection.resolvedPartId.isNotBlank()) {
                existing.resolvedPartId == selection.resolvedPartId
            } else {
                existing.partName.equals(selection.partName, ignoreCase = true)
            }
        }
        if (existingIdx >= 0) {
            val current = selectedParts[existingIdx]
            selectedParts[existingIdx] = current.copy(
                quantity = (current.quantity + selection.quantity).coerceAtMost(100_000L)
            )
        } else {
            selectedParts.add(selection)
        }
    }

    fun tryAppendPendingPart(): Boolean {
        val cleanName = partSearchQuery.trim()
        if (cleanName.isEmpty()) return true
        val qty = pendingQtyText.toLongOrNull() ?: 0L
        if (qty < 1L) {
            errorText = "Sasia e pjesës duhet të jetë të paktën 1."
            return false
        }
        val matched = pendingPickedPart?.takeIf { it.name.equals(cleanName, ignoreCase = true) }
            ?: inventory.firstOrNull { it.name.equals(cleanName, ignoreCase = true) || it.oemCode.equals(cleanName, ignoreCase = true) }
        addOrMergePart(
            ConsumedPartSelection(
                part = matched,
                partName = matched?.name ?: cleanName,
                unitLabel = matched?.unitLabel?.ifBlank { "copë" } ?: "copë",
                unitPriceLek = matched?.unitPriceLek ?: 0L,
                quantity = qty,
                inStockAvailable = matched?.quantity ?: 0L
            )
        )
        partSearchQuery = ""
        pendingPickedPart = null
        pendingQtyText = "1"
        partDropdownExpanded = false
        errorText = null
        return true
    }

    LaunchedEffect(scannedVin) {
        if (!scannedVin.isNullOrBlank()) {
            vin = scannedVin.trim().uppercase()
            vinCandidates = emptyList()
            vinStatusText = "VIN u plotësua automatikisht."
            onVinConsumed()
        }
    }

    // Zero-permission Photo Picker for instant VIN OCR straight from a gallery photo
    val vinPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isScanningVinPhoto = true
            vinStatusText = null
            vinCandidates = emptyList()
            scope.launch {
                val res = VinExtractor.recognizeFromUri(context, uri)
                isScanningVinPhoto = false
                res.onSuccess { list ->
                    when {
                        list.isEmpty() -> {
                            vinStatusText = "Nuk u gjet kod VIN në foto. Provoni një foto më të qartë."
                        }
                        list.size == 1 -> {
                            vin = list.first()
                            vinStatusText = "VIN u lexua nga fotoja dhe u plotësua."
                        }
                        else -> {
                            vin = list.first()
                            vinCandidates = list
                            vinStatusText = "U gjetën disa kode — zgjidhni të saktin:"
                        }
                    }
                }.onFailure {
                    vinStatusText = "Skanimi i fotos dështoi. Provoni përsëri."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (existingService == null) "Regjistro mjet" else "Edito shërbimin",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            SheetInput(plate, { plate = it.uppercase() }, "Targa (p.sh. AA 123 BB)", modifier = Modifier.testTag("svc_plate_input"))
            SheetInput(owner, { owner = it }, "Pronari / Klienti", modifier = Modifier.testTag("svc_owner_input"))
            SheetInput(model, { model = it }, "Modeli i mjetit", modifier = Modifier.testTag("svc_model_input"))
            SheetInput(
                value = vin,
                onValueChange = { vin = it.uppercase() },
                label = "VIN (opsional · skano nga foto)",
                modifier = Modifier.testTag("svc_vin_input"),
                trailingIcon = {
                    IconButton(
                        onClick = onScanVinClick,
                        modifier = Modifier.testTag("svc_scan_vin_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = "Skano VIN me kamerë",
                            tint = InkPrimary
                        )
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        vinPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanningVinPhoto,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("svc_scan_vin_photo_button")
                ) {
                    if (isScanningVinPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = InkPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Duke lexuar...", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                    } else {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Foto VIN", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = onScanVinClick,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("svc_scan_vin_live_button")
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Skano me kamerë", color = InkPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }
            vinStatusText?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (vinCandidates.isNotEmpty() || vin.isNotBlank()) ElectricBlueBright else CoralRed
                )
            }
            if (vinCandidates.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vinCandidates.forEach { candidate ->
                        FilterPillChip(
                            label = candidate,
                            selected = vin == candidate,
                            onClick = { vin = candidate }
                        )
                    }
                }
            }

            Text("Kategoria", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ServiceCategory.entries.forEach { cat ->
                    FilterPillChip(cat.label, category == cat, { category = cat })
                }
            }

            SheetInput(servicesText, { servicesText = it }, "Shërbimet e kryera")
            SheetInput(
                amountText,
                { amountText = it.filter(Char::isDigit) },
                "Shuma totale (L)",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.testTag("svc_amount_input")
            )

            // Mileage & Next service reminder
            HorizontalDivider(color = SubtleBorder)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(16.dp))
                Text("Kilometrazhi dhe kujtesa e radhës", style = MaterialTheme.typography.labelMedium, color = InkPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetInput(mileageText, { mileageText = it.filter(Char::isDigit) }, "Km aktuale", Modifier.weight(1f), KeyboardType.Number)
                SheetInput(nextKmText, { nextKmText = it.filter(Char::isDigit) }, "Km e radhës", Modifier.weight(1f), KeyboardType.Number)
            }
            SheetInput(nextDateText, { nextDateText = it }, "Data e radhës (YYYY-MM-DD, opsional)", placeholder = "p.sh. 2027-06-24")

            // Searchable dropdown part selector (in-stock deduction + out-of-stock order with client code)
            HorizontalDivider(color = SubtleBorder)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingService == null) "Pjesët për shërbimin" else "Shto pjesë shtesë",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary
                    )
                    if (!existingService?.clientCode.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricBlueContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = existingService?.clientCode.orEmpty(),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = ElectricBlueBright
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = partSearchQuery,
                        onValueChange = { next ->
                            partSearchQuery = next
                            pendingPickedPart = inventory.firstOrNull { it.name.equals(next.trim(), ignoreCase = true) }
                            partDropdownExpanded = true
                            errorText = null
                        },
                        label = { Text("Kërko ose shkruaj pjesë") },
                        placeholder = { Text("Emri i pjesës ose kodi OEM...", color = InkMuted) },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = InkSecondary)
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (partSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            partSearchQuery = ""
                                            pendingPickedPart = null
                                            partDropdownExpanded = true
                                        },
                                        modifier = Modifier.testTag("svc_clear_part_search")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Pastro", tint = InkMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { partDropdownExpanded = !partDropdownExpanded },
                                    modifier = Modifier.testTag("svc_part_dropdown_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (partDropdownExpanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                                        contentDescription = "Hap listën e pjesëve",
                                        tint = InkPrimary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SoftPillBg,
                            unfocusedContainerColor = SoftPillBg,
                            focusedBorderColor = InkPrimary,
                            unfocusedBorderColor = SubtleBorder,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { partFieldWidthPx = it.size.width }
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused && inventory.isNotEmpty()) {
                                    partDropdownExpanded = true
                                }
                            }
                            .testTag("svc_part_search_input")
                    )

                    DropdownMenu(
                        expanded = partDropdownExpanded && filteredParts.isNotEmpty(),
                        onDismissRequest = { partDropdownExpanded = false },
                        properties = PopupProperties(focusable = false),
                        containerColor = PureWhite,
                        modifier = Modifier
                            .then(
                                if (partFieldWidthPx > 0) {
                                    Modifier.width(with(density) { partFieldWidthPx.toDp() })
                                } else {
                                    Modifier.fillMaxWidth(0.9f)
                                }
                            )
                            .heightIn(max = 240.dp)
                    ) {
                        filteredParts.take(20).forEach { part ->
                            val inStock = part.quantity > 0L
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = part.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${part.oemCode} · ${part.categoryEnum.label}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (inStock) EmeraldContainer else AmberGoldContainer)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (inStock) "Në stok: ${part.quantity}" else "Pa stok",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (inStock) EmeraldGreen else AmberGold
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    partSearchQuery = part.name
                                    pendingPickedPart = part
                                    partDropdownExpanded = false
                                    errorText = null
                                }
                            )
                        }
                    }
                }

                // Live status hint for the currently typed/selected part
                val typedClean = partSearchQuery.trim()
                if (typedClean.isNotEmpty()) {
                    val liveMatch = pendingPickedPart?.takeIf { it.name.equals(typedClean, ignoreCase = true) }
                        ?: inventory.firstOrNull { it.name.equals(typedClean, ignoreCase = true) || it.oemCode.equals(typedClean, ignoreCase = true) }
                    val reqQty = (pendingQtyText.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                    val hintBg = when {
                        liveMatch == null || liveMatch.quantity <= 0L -> AmberGoldContainer
                        liveMatch.quantity >= reqQty -> EmeraldContainer
                        else -> AmberGoldContainer
                    }
                    val hintColor = when {
                        liveMatch == null || liveMatch.quantity <= 0L -> AmberGold
                        liveMatch.quantity >= reqQty -> EmeraldGreen
                        else -> AmberGold
                    }
                    val hintText = when {
                        liveMatch == null -> "Pjesa nuk është në stok · do të shkojë te porositë me kod klienti."
                        liveMatch.quantity <= 0L -> "Pa stok (0 ${liveMatch.unitLabel}) · do të shkojë te porositë me kod klienti."
                        liveMatch.quantity >= reqQty -> "Në stok: ${liveMatch.quantity} ${liveMatch.unitLabel} (zbritet nga stoku)."
                        else -> "Vetëm ${liveMatch.quantity} në stok · ${reqQty - liveMatch.quantity} shkojnë te porositë me kod klienti."
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(hintBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = hintColor
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SheetInput(
                        value = pendingQtyText,
                        onValueChange = { pendingQtyText = it.filter(Char::isDigit) },
                        label = "Sasia",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.42f).testTag("svc_part_qty_input")
                    )
                    Button(
                        onClick = { tryAppendPendingPart() },
                        enabled = typedClean.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(0.58f)
                            .height(52.dp)
                            .testTag("svc_add_part_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shto pjesën", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Selected parts chips/cards with stock vs order indicator
                if (selectedParts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedParts.forEachIndexed { idx, sel ->
                            val statusLabel = when {
                                sel.isFullyInStock -> "Në stok (-${sel.deductFromStockQty})"
                                sel.isOutOfStock -> "Pa stok · Porosi (${sel.orderShortageQty})"
                                else -> "Stok: -${sel.deductFromStockQty} · Porosi: ${sel.orderShortageQty}"
                            }
                            val statusBg = if (sel.isFullyInStock) EmeraldContainer else AmberGoldContainer
                            val statusFg = if (sel.isFullyInStock) EmeraldGreen else AmberGold

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SoftPillBg.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = sel.partName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(statusBg)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = statusLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = statusFg
                                            )
                                        }
                                        IconButton(
                                            onClick = { selectedParts.removeAt(idx) },
                                            modifier = Modifier.size(48.dp).testTag("svc_remove_part_$idx")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Hiq ${sel.partName}", tint = CoralRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (sel.quantity > 1L) {
                                                    selectedParts[idx] = sel.copy(quantity = sel.quantity - 1L)
                                                }
                                            },
                                            enabled = sel.quantity > 1L,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(28.dp).clip(CircleShape).background(PureWhite),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Filled.Remove, contentDescription = "Zbrit", tint = if (sel.quantity > 1L) InkPrimary else InkMuted, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(
                                            text = "${sel.quantity} ${sel.unitLabel}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = InkPrimary
                                        )
                                        IconButton(
                                            onClick = {
                                                selectedParts[idx] = sel.copy(quantity = (sel.quantity + 1L).coerceAtMost(100_000L))
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(28.dp).clip(CircleShape).background(InkPrimary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = "Shto", tint = PureWhite, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Show supplier selector ONLY when there are out-of-stock / shortage parts to order
                val hasShortage = selectedParts.any { it.orderShortageQty > 0L } || (typedClean.isNotEmpty() && run {
                    val m = pendingPickedPart?.takeIf { it.name.equals(typedClean, ignoreCase = true) }
                        ?: inventory.firstOrNull { it.name.equals(typedClean, ignoreCase = true) }
                    val q = (pendingQtyText.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                    m == null || m.quantity < q
                })
                if (hasShortage) {
                    if (suppliers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Pjesët pa stok shkojnë te porositë me kod klienti (furnitori):",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = ElectricBlueBright
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suppliers.forEach { sup ->
                                FilterPillChip(
                                    label = sup.name,
                                    selected = selectedOrderSupplier?.id == sup.id,
                                    onClick = { selectedOrderSupplier = sup }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Shënim: Shtoni një furnitor te Detyrime që pjesët pa stok të shkojnë te porositë.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (paid) "E paguar menjëherë" else "Regjistro si borxh klienti",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (paid) InkPrimary else AmberGold
                )
                Switch(checked = paid, onCheckedChange = { paid = it })
            }

            if (errorText != null) {
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
            }

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: -1L
                    val km = mileageText.toLongOrNull() ?: 0L
                    val nextKm = nextKmText.toLongOrNull() ?: 0L
                    val nextDate = nextDateText.trim()
                    val dateValid = nextDate.isEmpty() || Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(nextDate)
                    when {
                        plate.trim().length < 2 -> errorText = "Vendosni targën e mjetit."
                        owner.trim().isEmpty() -> errorText = "Vendosni emrin e pronarit."
                        model.trim().isEmpty() -> errorText = "Vendosni modelin e mjetit."
                        servicesText.trim().isEmpty() -> errorText = "Përshkruani shërbimin."
                        amount < 0L -> errorText = "Vendosni një shumë të vlefshme."
                        !dateValid -> errorText = "Formati i datës duhet të jetë YYYY-MM-DD."
                        else -> {
                            if (partSearchQuery.trim().isNotEmpty()) {
                                val ok = tryAppendPendingPart()
                                if (!ok) return@Button
                            }
                            val chosenParts = selectedParts.toList()
                            val needsOrder = chosenParts.any { it.orderShortageQty > 0L }
                            onSubmit(
                                plate, owner, model, vin, category, servicesText, amount, paid, km, nextKm, nextDate,
                                chosenParts,
                                if (needsOrder) selectedOrderSupplier ?: suppliers.firstOrNull() else null
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("svc_save_button")
            ) {
                Text(if (existingService == null) "Ruaj shërbimin" else "Ruaj ndryshimet", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceDetailSheet(
    service: ServiceRecord,
    linkedOrders: List<PurchaseOrder> = emptyList(),
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onExportInvoicePdf: () -> Unit,
    onShareWhatsAppPhoto: () -> Unit,
    onMarkPaid: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbanianLicensePlate(service.plate)
                PaidStatusBadge(if (service.paid) "Paguar" else "Borxh", isPositive = service.paid)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = service.ownerName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                if (service.clientCode.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricBlueContainer)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = ElectricBlueBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = service.clientCode,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = ElectricBlueBright
                        )
                    }
                }
            }
            Text("${service.vehicleModel} · ${service.categoryEnum.label} · ${formatTimestampLabel(service.createdAt, service.dateBucket)}", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            Text(service.servicesText, style = MaterialTheme.typography.bodyLarge, color = InkPrimary)

            if (service.vin.isNotBlank()) {
                Text("VIN ${service.vin}", fontFamily = JetBrainsMonoFamily, color = ElectricBlueBright)
            }

            if (service.mileageKm > 0L || service.nextServiceKm > 0L || service.nextServiceDate.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SoftPillBg)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (service.mileageKm > 0L) {
                        Text("Kilometrazhi aktual: ${formatNumber(service.mileageKm)} km", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                    }
                    if (service.nextServiceKm > 0L) {
                        Text("Shërbimi i radhës: ${formatNumber(service.nextServiceKm)} km", style = MaterialTheme.typography.bodyMedium, color = ElectricBlueBright)
                    }
                    if (service.nextServiceDate.isNotBlank()) {
                        Text("Data e radhës: ${service.nextServiceDate}", style = MaterialTheme.typography.bodyMedium, color = ElectricBlueBright)
                    }
                }
            }

            if (service.consumedPartsSummary.isNotBlank()) {
                Text("Pjesë: ${service.consumedPartsSummary}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }

            if (linkedOrders.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ElectricBlueContainer.copy(alpha = 0.55f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Porositë e lidhura (${linkedOrders.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ElectricBlueBright
                    )
                    linkedOrders.forEach { po ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "${po.poCode} · ${po.supplierName}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = InkPrimary
                                )
                                Text(
                                    text = po.resolvedItems.joinToString(", ") { "${it.partName} x${it.quantity}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            PaidStatusBadge(
                                label = po.statusEnum.label,
                                isPositive = po.statusEnum == OrderStatus.RECEIVED
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = SubtleBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Totali", style = MaterialTheme.typography.titleMedium, color = InkSecondary)
                Text(formatLek(service.amountLek), style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
            }

            if (service.categoryEnum == ServiceCategory.VAJ_FILTRA) {
                Button(
                    onClick = onShareWhatsAppPhoto,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_whatsapp_photo_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dërgo në WhatsApp (foto pa çmime)")
                }
            }

            Button(
                onClick = onExportInvoicePdf,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_invoice_pdf_button")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Eksporto Faturë PDF")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("edit_service_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edito", color = InkPrimary)
                }
                if (!service.paid) {
                    Button(
                        onClick = onMarkPaid,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlueBright, contentColor = PureWhite),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Shëno paguar")
                    }
                } else {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = CoralRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fshi", color = CoralRed)
                    }
                }
            }
            if (!service.paid) {
                TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Fshi regjistrimin", color = CoralRed)
                }
            }
        }
    }
}

@Composable
private fun SheetInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = InkMuted) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SoftPillBg,
            unfocusedContainerColor = SoftPillBg,
            focusedBorderColor = InkPrimary,
            unfocusedBorderColor = SubtleBorder,
            focusedTextColor = InkPrimary,
            unfocusedTextColor = InkPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}
