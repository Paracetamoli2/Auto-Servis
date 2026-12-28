package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClientPayment
import com.example.data.ServiceCategory
import com.example.data.ServiceRecord
import com.example.data.SupplierPayment
import com.example.data.WorkshopSnapshot
import com.example.data.dateBucketForDaysAgo
import com.example.data.formatLek
import com.example.ui.ReportPeriod
import com.example.ui.components.TopBrandBar
import com.example.ui.components.WorkshopCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.SubtleBorder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AnalyticsScreen(
    snapshot: WorkshopSnapshot,
    period: ReportPeriod,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onExportPdf: (List<ServiceRecord>, List<SupplierPayment>, List<ClientPayment>) -> Unit,
    onExportCsv: (List<ServiceRecord>, List<SupplierPayment>, List<ClientPayment>) -> Unit,
    onBellClick: () -> Unit,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowStockCount = snapshot.inventory.count { it.belowMinimum }
    val allowedBuckets = remember(period) {
        val days = period.days ?: return@remember null
        (0 until days).map { dateBucketForDaysAgo(it) }.toSet()
    }

    val filteredServices = remember(snapshot.services, allowedBuckets) {
        if (allowedBuckets == null) snapshot.services else snapshot.services.filter { it.dateBucket in allowedBuckets }
    }
    val filteredSupplierPayments = remember(snapshot.supplierPayments, allowedBuckets) {
        if (allowedBuckets == null) snapshot.supplierPayments else snapshot.supplierPayments.filter { it.dateBucket in allowedBuckets }
    }
    val filteredClientPayments = remember(snapshot.clientPayments, allowedBuckets) {
        if (allowedBuckets == null) snapshot.clientPayments else snapshot.clientPayments.filter { it.dateBucket in allowedBuckets }
    }

    val totalRevenue = filteredServices.sumOf { it.amountLek }
    val totalExpenses = filteredSupplierPayments.sumOf { it.amountLek }
    val totalCollected = filteredClientPayments.sumOf { it.amountLek }
    val netBalance = totalRevenue - totalExpenses

    // Daily buckets for the 7-day vertical tick chart (matching center reference image)
    val daySlots = remember(snapshot.services) {
        val sdfLabel = SimpleDateFormat("EEE", Locale.forLanguageTag("sq"))
        (6 downTo 0).map { daysAgo ->
            val bucket = dateBucketForDaysAgo(daysAgo)
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val label = sdfLabel.format(cal.time).take(3).replaceFirstChar { it.uppercase() }
            val rev = snapshot.services.filter { it.dateBucket == bucket }.sumOf { it.amountLek }
            val exp = snapshot.supplierPayments.filter { it.dateBucket == bucket }.sumOf { it.amountLek }
            Triple(label, rev, exp)
        }
    }

    val categoryTotals = remember(filteredServices) {
        ServiceCategory.entries.map { cat ->
            cat to filteredServices.filter { it.categoryEnum == cat }.sumOf { it.amountLek }
        }.sortedByDescending { it.second }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item(key = "top_bar") {
            TopBrandBar(
                title = "Raporte",
                hasAlertDot = lowStockCount > 0,
                onBellClick = onBellClick,
                onAvatarClick = onAvatarClick
            )
        }

        // --- "Xhiro ime" vertical bar tick chart matching center phone ---
        item(key = "income_section") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Xhiro ime", style = MaterialTheme.typography.titleMedium, color = InkSecondary)
                    PeriodDropdownPill(period = period, onSelect = onSelectPeriod)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formatLek(totalRevenue),
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, fontWeight = FontWeight.Normal),
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Filled.TrendingUp,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${filteredServices.size} shërbime · Arkëtuar ${formatLek(totalCollected)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                IncomeTickBarChart(daySlots = daySlots)
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // --- "Shpenzimet" smooth wave spline chart matching center phone ---
        item(key = "expenses_section") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shpenzimet (Furnitorë)", style = MaterialTheme.typography.titleMedium, color = InkSecondary)
                    PeriodDropdownPill(period = period, onSelect = onSelectPeriod)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "-${formatLek(totalExpenses)}",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp, fontWeight = FontWeight.Normal),
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Filled.TrendingDown,
                        contentDescription = null,
                        tint = CoralRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${filteredSupplierPayments.size} pagesa · Bilanc neto ${formatLek(netBalance)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                ExpensesWaveChart(daySlots = daySlots)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // --- Export & Category breakdown white sheet ---
        item(key = "breakdown_sheet") {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = PureWhite,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Sipas kategorisë", style = MaterialTheme.typography.titleMedium, color = InkPrimary)

                    categoryTotals.forEachIndexed { idx, (cat, amount) ->
                        val (bg, tint, icon) = when (cat) {
                            ServiceCategory.VAJ_FILTRA -> Triple(EmeraldContainer, EmeraldGreen, Icons.Filled.LocalGasStation)
                            ServiceCategory.FRENA -> Triple(AmberGoldContainer, AmberGold, Icons.Filled.RadioButtonChecked)
                            ServiceCategory.MOTOR -> Triple(ElectricBlueContainer, ElectricBlueBright, Icons.Filled.Build)
                            ServiceCategory.TJERA -> Triple(SoftPillBg, InkPrimary, Icons.Filled.DirectionsCar)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = cat.label, tint = tint, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(cat.label, style = MaterialTheme.typography.titleSmall, color = InkPrimary, modifier = Modifier.weight(1f))
                            Text(
                                text = "+${formatLek(amount)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                        }
                        if (idx < categoryTotals.lastIndex) {
                            HorizontalDivider(color = SubtleBorder)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onExportPdf(filteredServices, filteredSupplierPayments, filteredClientPayments) },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eksporto PDF", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { onExportCsv(filteredServices, filteredSupplierPayments, filteredClientPayments) },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = SoftPillBg, contentColor = InkPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eksporto CSV", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodDropdownPill(
    period: ReportPeriod,
    onSelect: (ReportPeriod) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(20.dp),
            color = PureWhite.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(period.label, style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = PureWhite) {
            ReportPeriod.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = InkPrimary) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun IncomeTickBarChart(daySlots: List<Triple<String, Long, Long>>) {
    val maxVal = daySlots.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    val peakIndex = daySlots.indexOfFirst { it.second == daySlots.maxOfOrNull { d -> d.second } }.coerceAtLeast(0)
    val peakValue = daySlots.getOrNull(peakIndex)?.second ?: 0L

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barCount = 49
                val step = size.width / barCount
                val baseline = size.height - 6.dp.toPx()

                for (i in 0 until barCount) {
                    val slotIdx = (i / 7).coerceIn(0, 6)
                    val value = daySlots[slotIdx].second
                    val norm = (value.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
                    val barHeight = (baseline - 30.dp.toPx()) * norm
                    val isPeak = slotIdx == peakIndex && value > 0L

                    drawRoundRect(
                        color = if (isPeak) InkPrimary else InkPrimary.copy(alpha = 0.24f),
                        topLeft = Offset(i * step + 1.dp.toPx(), baseline - barHeight),
                        size = Size((step - 2.dp.toPx()).coerceAtLeast(2f), barHeight),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // Soft baseline
                drawLine(
                    color = InkPrimary.copy(alpha = 0.14f),
                    start = Offset(0f, baseline),
                    end = Offset(size.width, baseline),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (peakValue > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = (((peakIndex - 3) * 32).coerceIn(-90, 90)).dp, y = 4.dp)
                        .rotate(-6f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(InkPrimary)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = formatLek(peakValue),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            daySlots.forEachIndexed { idx, (label, _, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (idx == peakIndex) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (idx == peakIndex) InkPrimary else InkMuted
                )
            }
        }
    }
}

@Composable
private fun ExpensesWaveChart(daySlots: List<Triple<String, Long, Long>>) {
    val maxVal = daySlots.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
    val peakIdx = daySlots.indexOfFirst { it.third == daySlots.maxOfOrNull { d -> d.third } }.coerceAtLeast(0)
    val peakVal = daySlots.getOrNull(peakIdx)?.third ?: 0L

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height - 14.dp.toPx()
                val step = w / (daySlots.size - 1).coerceAtLeast(1)

                fun buildSmoothPath(values: List<Float>): Path {
                    val path = Path()
                    val pts = values.mapIndexed { i, v ->
                        Offset(i * step, h - (v * (h - 30.dp.toPx())) - 8.dp.toPx())
                    }
                    path.moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.lastIndex) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        path.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                    return path
                }

                val expValues = daySlots.map { (it.third.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 0.95f) }
                val revValues = daySlots.map { (it.second.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 0.95f) }

                val expPath = buildSmoothPath(expValues)
                val revPath = buildSmoothPath(revValues)

                drawPath(
                    path = revPath,
                    color = InkPrimary.copy(alpha = 0.28f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = expPath,
                    brush = Brush.horizontalGradient(listOf(InkPrimary.copy(alpha = 0.55f), InkPrimary)),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                val px = peakIdx * step
                val py = h - (expValues[peakIdx] * (h - 30.dp.toPx())) - 8.dp.toPx()
                drawLine(
                    color = InkPrimary.copy(alpha = 0.35f),
                    start = Offset(px, py),
                    end = Offset(px, h),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawCircle(color = PureWhite, radius = 6.dp.toPx(), center = Offset(px, py))
                drawCircle(color = InkPrimary, radius = 4.dp.toPx(), center = Offset(px, py))
            }

            if (peakVal > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = (((peakIdx - 3) * 34).coerceIn(-90, 90)).dp, y = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(InkPrimary)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = formatLek(peakVal),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            daySlots.forEach { (label, _, _) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
            }
        }
    }
}
