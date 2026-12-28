package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.WorkshopSettings
import com.example.ui.components.PearlGlassCard
import com.example.ui.components.TopBrandBar
import com.example.ui.components.WorkshopCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.SubtleBorder

@Composable
fun SettingsScreen(
    settings: WorkshopSettings,
    userEmail: String?,
    isGuest: Boolean,
    lowStockCount: Int,
    onSaveSettings: (workshopName: String, dailyGoalLek: Long, usingSampleData: Boolean) -> Unit,
    onResetSampleData: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onSignOut: () -> Unit,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(settings) { mutableStateOf(settings.workshopName) }
    var goalText by remember(settings) { mutableStateOf(settings.dailyGoalLek.toString()) }
    var usingSample by remember(settings) { mutableStateOf(settings.usingSampleData) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "top_bar") {
            TopBrandBar(
                title = "Cilësimet",
                hasAlertDot = lowStockCount > 0,
                onBellClick = onBellClick,
                onAvatarClick = {}
            )
        }

        item(key = "profile_card") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                PearlGlassCard(cornerRadius = 24.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PureWhite)
                                .border(1.dp, SubtleBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_auto_kopaci),
                                contentDescription = "Logo Auto Kopaci",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(settings.workshopName, style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                            Text(
                                text = when {
                                    isGuest -> "Mysafir · ruhet lokalisht"
                                    userEmail != null -> userEmail
                                    else -> "Llogaria Google"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isGuest) AmberGold else InkSecondary
                            )
                        }
                    }
                }
            }
        }

        item(key = "workshop_form") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                WorkshopCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Të dhënat e servisit", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Emri i servisit") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SoftPillBg,
                                unfocusedContainerColor = SoftPillBg,
                                focusedBorderColor = InkPrimary,
                                unfocusedBorderColor = SubtleBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_name_input")
                        )
                        OutlinedTextField(
                            value = goalText,
                            onValueChange = { goalText = it.filter(Char::isDigit) },
                            label = { Text("Synimi ditor i xhiros (L)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SoftPillBg,
                                unfocusedContainerColor = SoftPillBg,
                                focusedBorderColor = InkPrimary,
                                unfocusedBorderColor = SubtleBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_goal_input")
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = usingSample, onCheckedChange = { usingSample = it })
                            Text("Shfaq etiketën \"Version prove\"", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        }
                        if (errorText != null) {
                            Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                        }
                        Button(
                            onClick = {
                                val goal = goalText.toLongOrNull() ?: 0L
                                when {
                                    name.trim().isEmpty() -> errorText = "Emri i servisit është i detyrueshëm."
                                    goal <= 0L -> errorText = "Synimi ditor duhet të jetë më i madh se 0."
                                    else -> {
                                        errorText = null
                                        onSaveSettings(name, goal, usingSample)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_button")
                        ) {
                            Text("Ruaj ndryshimet", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        item(key = "exports_card") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                WorkshopCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Eksportim i shpejtë", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onExportPdf,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Raport PDF", color = InkPrimary)
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Raport CSV", color = InkPrimary)
                            }
                        }
                        HorizontalDivider(color = SubtleBorder)
                        if (!showResetConfirm) {
                            OutlinedButton(
                                onClick = { showResetConfirm = true },
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Rikthe të dhënat shembull", color = AmberGold)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { showResetConfirm = false },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Anulo", color = InkSecondary)
                                }
                                Button(
                                    onClick = {
                                        showResetConfirm = false
                                        onResetSampleData()
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = PureWhite),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Po, rikthe")
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, if (isGuest) ElectricBlueBright else CoralRed.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.Filled.Logout,
                                contentDescription = null,
                                tint = if (isGuest) ElectricBlueBright else CoralRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isGuest) "Hyr me Google / Dil nga mysafiri" else "Dil nga llogaria",
                                color = if (isGuest) ElectricBlueBright else CoralRed
                            )
                        }
                    }
                }
            }
        }
    }
}
