package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InventoryPart
import com.example.data.PartCategory
import com.example.data.WorkshopSnapshot
import com.example.data.formatLek
import com.example.data.formatNumber
import com.example.ui.components.CircularGlassAction
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterPillChip
import com.example.ui.components.PartCategoryIcon
import com.example.ui.components.PearlGlassCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TickInactive

@Composable
fun InventoryScreen(
    snapshot: WorkshopSnapshot,
    searchQuery: String,
    filterLowOnly: Boolean,
    categoryFilter: PartCategory?,
    onSearchChange: (String) -> Unit,
    onSelectAll: () -> Unit,
    onSelectLowOnly: () -> Unit,
    onSelectCategory: (PartCategory) -> Unit,
    onAddPartClick: () -> Unit,
    onEditPartClick: (InventoryPart) -> Unit,
    onOrderPartClick: (InventoryPart) -> Unit,
    onCreateOrderClick: () -> Unit,
    onScanBarcodeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalUnits = snapshot.inventory.sumOf { it.quantity }
    val totalValueLek = snapshot.inventory.sumOf { it.totalValueLek }

    val query = searchQuery.trim().lowercase()
    val filteredParts = snapshot.inventory.filter { part ->
        val matchesQuery = query.isEmpty() ||
            part.name.lowercase().contains(query) ||
            part.oemCode.lowercase().contains(query) ||
            part.description.lowercase().contains(query)
        val matchesFilter = when {
            filterLowOnly -> part.belowMinimum
            categoryFilter != null -> part.categoryEnum == categoryFilter
            else -> true
        }
        matchesQuery && matchesFilter
    }

    var deckIndex by remember { mutableIntStateOf(0) }
    val featuredList = snapshot.inventory.ifEmpty { emptyList() }
    val activeFeatured = if (featuredList.isNotEmpty()) featuredList[deckIndex % featuredList.size] else null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("inventory_screen"),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        // Header mirroring right reference screen ("Cards" + "Order a card" white pill)
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Inventari",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = "${formatNumber(totalUnits)} njësi · ${formatLek(totalValueLek)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Surface(
                    onClick = onAddPartClick,
                    shape = RoundedCornerShape(24.dp),
                    color = PureWhite,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_part_button")
                ) {
                    Text(
                        text = "Shto pjesë",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Stacked frosted pearl card deck mirroring the right phone in the reference photo!
        if (activeFeatured != null) {
            item(key = "stacked_deck") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .height(212.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Back card 2
                    if (featuredList.size > 2) {
                        PearlGlassCard(
                            cornerRadius = 22.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(172.dp)
                                .offset(y = (-34).dp)
                                .scale(0.86f)
                                .alpha(0.45f)
                        ) {}
                    }
                    // Back card 1
                    if (featuredList.size > 1) {
                        PearlGlassCard(
                            cornerRadius = 22.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(172.dp)
                                .offset(y = (-17).dp)
                                .scale(0.93f)
                                .alpha(0.72f)
                        ) {}
                    }
                    // Front active pearl card
                    PearlGlassCard(
                        cornerRadius = 24.dp,
                        onClick = {
                            if (featuredList.size > 1) deckIndex++
                            else onEditPartClick(activeFeatured)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeFeatured.categoryEnum.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "${(deckIndex % featuredList.size) + 1}/${featuredList.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                            Column {
                                Text(
                                    text = activeFeatured.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "•••• ${activeFeatured.oemCode.takeLast(6)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 13.sp,
                                    color = InkSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${activeFeatured.quantity} ${activeFeatured.unitLabel} · min. ${activeFeatured.minQuantity}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (activeFeatured.belowMinimum) AmberGold else InkPrimary
                                )
                                Text(
                                    text = formatLek(activeFeatured.unitPriceLek),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3 circular white action buttons mirroring "Show PIN / Card Details / Freeze Card"
        item(key = "quick_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CircularGlassAction(
                    icon = Icons.Filled.QrCodeScanner,
                    label = "Skano QR",
                    onClick = onScanBarcodeClick,
                    testTag = "inv_quick_scan"
                )
                CircularGlassAction(
                    icon = Icons.Filled.Add,
                    label = "Shto pjesë",
                    onClick = onAddPartClick,
                    testTag = "inv_quick_add"
                )
                CircularGlassAction(
                    icon = Icons.Filled.WarningAmber,
                    label = "Nën min.",
                    onClick = onSelectLowOnly,
                    iconTint = if (filterLowOnly) AmberGold else InkPrimary,
                    testTag = "inv_quick_low"
                )
            }
        }

        // Jet-black pill + white pill matching "Add to Apple Wallet / Activate Card"
        item(key = "pill_ctas") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreateOrderClick,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("inventory_create_order_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Krijo porosi (1 ose më shumë pjesë)", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onScanBarcodeClick,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = PureWhite, contentColor = InkPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("scan_barcode_button")
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Skano barkod / QR", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // White rounded catalog sheet
        item(key = "catalog_sheet") {
            Surface(
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = PureWhite,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inventory_search_input"),
                        placeholder = { Text("Kërko pjesë ose kod OEM", color = InkMuted) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = InkSecondary) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Pastro kërkimin", tint = InkSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SoftPillBg,
                            unfocusedContainerColor = SoftPillBg,
                            focusedBorderColor = InkPrimary,
                            unfocusedBorderColor = SubtleBorder,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPillChip("Të gjitha", !filterLowOnly && categoryFilter == null, onSelectAll, testTag = "inv_filter_all")
                        FilterPillChip("Nën minimum", filterLowOnly, onSelectLowOnly, testTag = "inv_filter_low")
                        PartCategory.entries.forEach { cat ->
                            FilterPillChip(
                                label = cat.label,
                                selected = categoryFilter == cat,
                                onClick = { onSelectCategory(cat) },
                                testTag = "inv_filter_${cat.name.lowercase()}"
                            )
                        }
                    }

                    if (filteredParts.isEmpty()) {
                        EmptyStateCard(
                            title = "Asnjë pjesë nuk u gjet",
                            subtitle = "Provoni një kod OEM tjetër, skanoni barkodin ose shtoni një pjesë të re."
                        )
                    } else {
                        filteredParts.forEachIndexed { idx, part ->
                            InventoryPartRow(
                                part = part,
                                onClick = { onEditPartClick(part) },
                                onOrderClick = { onOrderPartClick(part) }
                            )
                            if (idx < filteredParts.lastIndex) {
                                HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(start = 54.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryPartRow(
    part: InventoryPart,
    onClick: () -> Unit,
    onOrderClick: () -> Unit
) {
    val isLow = part.belowMinimum
    val ratio = if (part.minQuantity <= 0L) 1f else (part.quantity.toFloat() / (part.minQuantity.toFloat() * 1.5f)).coerceIn(0.08f, 1f)
    val accentColor = if (isLow) AmberGold else ElectricBlueBright

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag("part_card_${part.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PartCategoryIcon(category = part.categoryEnum, belowMinimum = isLow)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = part.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = formatLek(part.unitPriceLek),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
            }
            Text(
                text = "${part.oemCode} · ${part.quantity} ${part.unitLabel} (min. ${part.minQuantity})",
                style = MaterialTheme.typography.bodySmall,
                color = if (isLow) AmberGold else InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(TickInactive)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Surface(
            onClick = onOrderClick,
            shape = RoundedCornerShape(18.dp),
            color = SoftPillBg,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("order_part_button_${part.id}")
        ) {
            Text(
                text = "Porosit",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}
