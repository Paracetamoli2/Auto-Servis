package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PartCategory
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistCanvas
import com.example.ui.theme.PlateBandBlue
import com.example.ui.theme.PlateText
import com.example.ui.theme.PlateWhite
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyMistMid
import com.example.ui.theme.SkyMistTop
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.SubtleBorder

@Composable
fun SkyMistBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sky_mist_bg_1798107483408)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SkyMistTop, SkyMistMid, MistCanvas)
                )
            )
    ) {
        AsyncImage(
            model = R.drawable.img_sky_mist_bg_1798107483408,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        content()
    }
}

@Composable
fun PearlGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_pearl_card_bg_1798107482294)
    } else null

    Box(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = Color(0x286A8CA6),
                spotColor = Color(0x286A8CA6)
            )
            .clip(shape)
            .background(PureWhite.copy(alpha = 0.88f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(1.dp, GlassBorder.copy(alpha = 0.92f), shape)
    ) {
        AsyncImage(
            model = R.drawable.img_pearl_card_bg_1798107482294,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            alpha = 0.92f,
            modifier = Modifier.matchParentSize()
        )
        // Subtle luminous sheen on top-left for text legibility
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            PureWhite.copy(alpha = 0.60f),
                            PureWhite.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        )
        content()
    }
}

@Composable
fun TopBrandBar(
    title: String,
    isHomeLogo: Boolean = false,
    hasAlertDot: Boolean = false,
    onBellClick: () -> Unit,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_owner_avatar_1798107482692)
    } else null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isHomeLogo) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_auto_kopaci),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.height(42.dp)
                )
            }
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(GlassWhite)
                    .border(1.dp, GlassBorder, CircleShape)
                    .clickable(onClick = onBellClick)
                    .testTag("top_bell_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Njoftime stok i ulët",
                    tint = InkPrimary,
                    modifier = Modifier.size(20.dp)
                )
                if (hasAlertDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-8).dp, y = 8.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(CoralRed)
                            .border(1.dp, PureWhite, CircleShape)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, PureWhite, CircleShape)
                    .clickable(onClick = onAvatarClick)
                    .testTag("top_avatar_button")
            ) {
                AsyncImage(
                    model = R.drawable.img_owner_avatar_1798107482692,
                    contentDescription = "Profili i servisit",
                    placeholder = avatarPreview,
                    error = avatarPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun WorkshopCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = PureWhite,
    borderColor: Color = SubtleBorder,
    cornerRadius: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, borderColor),
            content = content
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, borderColor),
            content = content
        )
    }
}

@Composable
fun CircularGlassAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = InkPrimary,
    testTag: String? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(54.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color(0x18000000), spotColor = Color(0x18000000))
                .clip(CircleShape)
                .background(PureWhite)
                .border(1.dp, SubtleBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            maxLines = 1
        )
    }
}

@Composable
fun ActionPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = PureWhite.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, GlassBorder),
        shadowElevation = 2.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = InkPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun AlbanianLicensePlate(
    plate: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PlateWhite)
            .border(1.dp, StrongBorder, RoundedCornerShape(4.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(22.dp)
                .background(PlateBandBlue)
        )
        Text(
            text = plate.uppercase(),
            modifier = Modifier.padding(horizontal = 6.dp),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = PlateText,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(22.dp)
                .background(PlateBandBlue)
        )
    }
}

@Composable
fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val bg = if (selected) InkPrimary else PureWhite
    val border = if (selected) InkPrimary else SubtleBorder
    val textColor = if (selected) PureWhite else InkSecondary

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun PaidStatusBadge(
    label: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (isPositive) EmeraldContainer else CoralContainer
    val fg = if (isPositive) EmeraldGreen else CoralRed
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun PartCategoryIcon(
    category: PartCategory,
    belowMinimum: Boolean,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (category) {
        PartCategory.FILTRA -> Icons.Filled.FilterAlt
        PartCategory.VAJRA -> Icons.Filled.WaterDrop
        PartCategory.FRENA -> Icons.Filled.RadioButtonChecked
        PartCategory.ELEKTRIKE -> Icons.Filled.BatteryChargingFull
        PartCategory.TJERA -> Icons.Filled.Build
    }
    val bg = if (belowMinimum) AmberGoldContainer else SoftPillBg
    val tint = if (belowMinimum) AmberGold else InkPrimary
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category.label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    WorkshopCard(modifier = modifier, containerColor = PureWhite) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ElectricBlueContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Inbox,
                    contentDescription = title,
                    tint = ElectricBlueBright,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
