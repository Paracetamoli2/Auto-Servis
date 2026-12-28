package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ServiceCategory
import com.example.data.ServiceRecord
import com.example.data.WorkshopSnapshot
import com.example.data.dateBucketForDaysAgo
import com.example.data.formatLek
import com.example.data.formatNumber
import com.example.data.formatTimestampLabel
import com.example.ui.components.ActionPillButton
import com.example.ui.components.AlbanianLicensePlate
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterPillChip
import com.example.ui.components.PearlGlassCard
import com.example.ui.components.TopBrandBar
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
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.SubtleBorder

@Composable
fun HomeScreen(
    snapshot: WorkshopSnapshot,
    selectedFilter: ServiceCategory?,
    searchQuery: String,
    isGuest: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (ServiceCategory?) -> Unit,
    onRegisterVehicleClick: () -> Unit,
    onOpenAnalyticsClick: () -> Unit,
    onOpenInventoryClick: () -> Unit,
    onOpenDebtsClick: () -> Unit,
    onLowStockClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onServiceClick: (ServiceRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayBucket = dateBucketForDaysAgo(0)
    val todayServices = snapshot.services.filter { it.dateBucket == todayBucket }
    val todayRevenueLek = todayServices.sumOf { it.amountLek }

    val totalUnits = snapshot.inventory.sumOf { it.quantity }
    val totalValueLek = snapshot.inventory.sumOf { it.totalValueLek }
    val lowStockCount = snapshot.inventory.count { it.belowMinimum }
    val totalSupplierDebt = snapshot.suppliers.sumOf { it.debtLek }
    val totalClientDebt = snapshot.clients.sumOf { it.debtLek }

    var showAmount by remember { mutableStateOf(true) }
    var showSearch by remember { mutableStateOf(false) }
    var showFilterChips by remember { mutableStateOf(false) }

    val query = searchQuery.trim().lowercase()
    val filteredServices = snapshot.services.filter { svc ->
        val matchesCategory = selectedFilter == null || svc.categoryEnum == selectedFilter
        val matchesQuery = query.isEmpty() ||
            svc.plate.lowercase().contains(query) ||
            svc.vin.lowercase().contains(query) ||
            svc.ownerName.lowercase().contains(query) ||
            svc.vehicleModel.lowercase().contains(query) ||
            svc.clientCode.lowercase().contains(query)
        matchesCategory && matchesQuery
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item(key = "top_bar") {
            TopBrandBar(
                title = snapshot.settings.workshopName,
                isHomeLogo = true,
                hasAlertDot = lowStockCount > 0,
                onBellClick = onLowStockClick,
                onAvatarClick = onSettingsClick
            )
        }

        item(key = "greeting") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Text(
                    text = when {
                        isGuest -> "Modaliteti mysafir · lokal"
                        snapshot.settings.usingSampleData -> "Pasqyra e Servisit · prove"
                        else -> "Pasqyra Financiare e Servisit"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Mirë se vini, Kopaci",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp),
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        item(key = "hero_cards") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "card_revenue") {
                    PearlGlassCard(
                        onClick = onOpenAnalyticsClick,
                        modifier = Modifier
                            .fillParentMaxWidth(0.84f)
                            .height(190.dp)
                            .testTag("revenue_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(InkPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "L",
                                        color = PureWhite,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                Text(
                                    text = "ALL · Xhiro sot",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                            }

                            Column {
                                Text(
                                    text = "Gjendja ditore",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (showAmount) formatLek(todayRevenueLek) else "•••••• L",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.Normal,
                                            fontSize = 32.sp
                                        ),
                                        color = InkPrimary,
                                        maxLines = 1
                                    )
                                    IconButton(
                                        onClick = { showAmount = !showAmount },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showAmount) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                            contentDescription = "Shfaq ose fshih shumën",
                                            tint = InkPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                val progress = (todayRevenueLek.toFloat() / snapshot.settings.dailyGoalLek.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(InkPrimary.copy(alpha = 0.12f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progress)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(InkPrimary)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Shërbime sot", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        Text(
                                            "${todayServices.size} mjete",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = InkPrimary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Synimi ditor", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        Text(
                                            formatLek(snapshot.settings.dailyGoalLek),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "card_inventory") {
                    PearlGlassCard(
                        onClick = onOpenInventoryClick,
                        modifier = Modifier
                            .width(236.dp)
                            .height(190.dp)
                            .testTag("inventory_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Inventari",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                            Column {
                                Text("Vlera totale", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Text(
                                    text = formatLek(totalValueLek),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = InkPrimary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${formatNumber(totalUnits)} njësi",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkSecondary
                                )
                                Text(
                                    "$lowStockCount nën min.",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (lowStockCount > 0) AmberGold else EmeraldGreen
                                )
                            }
                        }
                    }
                }

                item(key = "card_debts") {
                    PearlGlassCard(
                        onClick = onOpenDebtsClick,
                        modifier = Modifier
                            .width(236.dp)
                            .height(190.dp)
                            .testTag("debts_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Detyrimet",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Furnitorëve", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Text(formatLek(totalSupplierDebt), style = MaterialTheme.typography.headlineSmall, color = CoralRed)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Nga klientët", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Text(formatLek(totalClientDebt), style = MaterialTheme.typography.titleMedium, color = EmeraldGreen)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        item(key = "action_pills") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionPillButton(
                        label = "Regjistro",
                        icon = Icons.Filled.NorthEast,
                        onClick = onRegisterVehicleClick,
                        testTag = "home_pill_register"
                    )
                    ActionPillButton(
                        label = "Raporte",
                        icon = Icons.Filled.Check,
                        onClick = onOpenAnalyticsClick,
                        testTag = "home_pill_reports"
                    )
                    Surface(
                        onClick = onSettingsClick,
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.90f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Më shumë veprime",
                                tint = InkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(46.dp)
                        .shadow(6.dp, CircleShape, ambientColor = Color(0x30000000), spotColor = Color(0x30000000))
                        .clip(CircleShape)
                        .background(InkPrimary)
                        .clickable(onClick = onRegisterVehicleClick)
                        .testTag("register_vehicle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Regjistro mjet të ri",
                        tint = PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Pure white rounded bottom-sheet container matching the screenshot
        item(key = "sheet_container") {
            Surface(
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = PureWhite,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showFilterChips = !showFilterChips },
                            modifier = Modifier.testTag("toggle_service_filter_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = "Filtro shërbimet",
                                tint = if (selectedFilter != null) ElectricBlueBright else InkPrimary
                            )
                        }
                        Text(
                            text = "Historiku i mjeteve",
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )
                        IconButton(
                            onClick = {
                                showSearch = !showSearch
                                if (!showSearch) onSearchChange("")
                            },
                            modifier = Modifier.testTag("toggle_service_search_button")
                        ) {
                            Icon(
                                imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "Kërko targë, VIN ose klient",
                                tint = InkPrimary
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSearch || searchQuery.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Kërko targë, VIN, kod ose klient...", color = InkMuted) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = InkSecondary) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Pastro", tint = InkSecondary)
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
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 6.dp)
                                .testTag("home_search_input")
                        )
                    }

                    AnimatedVisibility(visible = showFilterChips || selectedFilter != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 6.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterPillChip(
                                label = "Të gjitha",
                                selected = selectedFilter == null,
                                onClick = { onSelectFilter(null) },
                                testTag = "service_filter_all"
                            )
                            ServiceCategory.entries.forEach { cat ->
                                FilterPillChip(
                                    label = cat.label,
                                    selected = selectedFilter == cat,
                                    onClick = { onSelectFilter(cat) },
                                    testTag = "service_filter_${cat.name.lowercase()}"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (filteredServices.isEmpty()) {
                        EmptyStateCard(
                            title = "Asnjë shërbim nuk u gjet",
                            subtitle = "Provoni një targë tjetër ose shtypni \"+\" për të regjistruar një mjet."
                        )
                    } else {
                        filteredServices.forEachIndexed { idx, service ->
                            ServiceTransactionRow(
                                service = service,
                                onClick = { onServiceClick(service) }
                            )
                            if (idx < filteredServices.lastIndex) {
                                HorizontalDivider(
                                    color = SubtleBorder,
                                    modifier = Modifier.padding(start = 56.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceTransactionRow(
    service: ServiceRecord,
    onClick: () -> Unit
) {
    val (bg, tint, icon) = when (service.categoryEnum) {
        ServiceCategory.VAJ_FILTRA -> Triple(EmeraldContainer, EmeraldGreen, Icons.Filled.LocalGasStation)
        ServiceCategory.FRENA -> Triple(AmberGoldContainer, AmberGold, Icons.Filled.RadioButtonChecked)
        ServiceCategory.MOTOR -> Triple(ElectricBlueContainer, ElectricBlueBright, Icons.Filled.Build)
        ServiceCategory.TJERA -> Triple(SoftPillBg, InkPrimary, Icons.Filled.DirectionsCar)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
            .testTag("service_card_${service.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = service.categoryEnum.label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = service.ownerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                AlbanianLicensePlate(plate = service.plate)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${service.vehicleModel} · ${formatTimestampLabel(service.createdAt, service.dateBucket)}${if (service.mileageKm > 0L) " · ${formatNumber(service.mileageKm)} km" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (service.nextServiceKm > 0L || service.nextServiceDate.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = ElectricBlueBright,
                        modifier = Modifier.size(12.dp)
                    )
                    val remText = buildString {
                        if (service.nextServiceKm > 0L) append("${formatNumber(service.nextServiceKm)} km")
                        if (service.nextServiceDate.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(service.nextServiceDate)
                        }
                    }
                    Text(
                        text = "Radhës: $remText",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlueBright,
                        maxLines = 1
                    )
                }
            } else if (service.vin.isNotBlank()) {
                Text(
                    text = service.vin,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = (if (service.paid) "+" else "") + formatLek(service.amountLek),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (service.paid) "Paguar" else "Borxh",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (service.paid) EmeraldGreen else CoralRed
            )
        }
    }
}
