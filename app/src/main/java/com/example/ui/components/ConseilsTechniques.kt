package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.AdviceSeverity
import com.example.domain.engine.PracticalAdviceItem
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarEmerald
import com.example.ui.theme.SolarTerracotta

private enum class AdviceFilter(val label: String) {
    ALL("Tous"),
    WARNINGS("Alertes"),
    INFOS("Infos"),
    SUCCESS("Conformes")
}

@Composable
fun ConseilsTechniques(
    adviceItems: List<PracticalAdviceItem>,
    projectName: String? = null,
    onApplyRecommendedCables: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sortedItems = remember(adviceItems) {
        adviceItems.sortedBy {
            when (it.severity) {
                AdviceSeverity.WARNING -> 0
                AdviceSeverity.INFO -> 1
                AdviceSeverity.SUCCESS -> 2
            }
        }
    }

    val warningCount = remember(sortedItems) { sortedItems.count { it.severity == AdviceSeverity.WARNING } }
    val infoCount = remember(sortedItems) { sortedItems.count { it.severity == AdviceSeverity.INFO } }
    val successCount = remember(sortedItems) { sortedItems.count { it.severity == AdviceSeverity.SUCCESS } }
    val hasCableWarning = remember(sortedItems) {
        sortedItems.any { it.id == "bad_pv_cable" || it.id == "bad_reg_bat_cable" }
    }

    var selectedFilter by remember { mutableStateOf(AdviceFilter.ALL) }
    var showAllItems by remember { mutableStateOf(true) }

    val filteredItems = remember(sortedItems, selectedFilter) {
        when (selectedFilter) {
            AdviceFilter.ALL -> sortedItems
            AdviceFilter.WARNINGS -> sortedItems.filter { it.severity == AdviceSeverity.WARNING }
            AdviceFilter.INFOS -> sortedItems.filter { it.severity == AdviceSeverity.INFO }
            AdviceFilter.SUCCESS -> sortedItems.filter { it.severity == AdviceSeverity.SUCCESS }
        }
    }

    val headerAccent = if (warningCount > 0) SolarTerracotta else SolarEmerald
    val borderColor = if (warningCount > 0) {
        SolarTerracotta.copy(alpha = 0.45f)
    } else {
        SolarEmerald.copy(alpha = 0.35f)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (warningCount > 0) {
                SolarTerracotta.copy(alpha = 0.06f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("conseils_techniques_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row with normative badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (warningCount > 0) Icons.Default.GppMaybe else Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = headerAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Conseils Techniques",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (!projectName.isNullOrBlank()) {
                                "Audit « $projectName » • UTE C 15-712 / EN 50618 / NF C 15-100"
                            } else {
                                "Normes UTE C 15-712-1/2 • EN 50618 • NF C 15-100"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = headerAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (warningCount > 0) {
                            "$warningCount alerte${if (warningCount > 1) "s" else ""}"
                        } else {
                            "Conforme"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = headerAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Severity filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == AdviceFilter.ALL,
                    onClick = { selectedFilter = AdviceFilter.ALL },
                    label = { Text("Tous (${sortedItems.size})") },
                    modifier = Modifier.testTag("conseils_filter_all")
                )
                FilterChip(
                    selected = selectedFilter == AdviceFilter.WARNINGS,
                    onClick = { selectedFilter = AdviceFilter.WARNINGS },
                    label = { Text("Alertes ($warningCount)") },
                    modifier = Modifier.testTag("conseils_filter_warnings")
                )
                FilterChip(
                    selected = selectedFilter == AdviceFilter.INFOS,
                    onClick = { selectedFilter = AdviceFilter.INFOS },
                    label = { Text("Infos ($infoCount)") },
                    modifier = Modifier.testTag("conseils_filter_infos")
                )
                FilterChip(
                    selected = selectedFilter == AdviceFilter.SUCCESS,
                    onClick = { selectedFilter = AdviceFilter.SUCCESS },
                    label = { Text("Conformes ($successCount)") },
                    modifier = Modifier.testTag("conseils_filter_success")
                )
            }

            if (filteredItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SolarEmerald.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, SolarEmerald.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SolarEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedFilter == AdviceFilter.WARNINGS) {
                                "Aucune alerte normative détectée pour les équipements et câbles sélectionnés."
                            } else {
                                "Aucune recommandation dans cette catégorie."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                val visibleItems = if (showAllItems || filteredItems.size <= 3) {
                    filteredItems
                } else {
                    filteredItems.take(3)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleItems.forEach { tip ->
                        val accent = when (tip.severity) {
                            AdviceSeverity.WARNING -> SolarTerracotta
                            AdviceSeverity.SUCCESS -> SolarEmerald
                            AdviceSeverity.INFO -> SolarAmber
                        }
                        val icon = when (tip.severity) {
                            AdviceSeverity.WARNING -> Icons.Default.Warning
                            AdviceSeverity.SUCCESS -> Icons.Default.CheckCircle
                            AdviceSeverity.INFO -> Icons.Default.Info
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("conseil_item_${tip.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tip.category,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accent.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = tip.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tip.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = tip.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredItems.size > 3) {
                    TextButton(
                        onClick = { showAllItems = !showAllItems },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            if (showAllItems) "Réduire la liste"
                            else "Voir les ${filteredItems.size - 3} autres conseils"
                        )
                    }
                }
            }

            AnimatedVisibility(visible = hasCableWarning && onApplyRecommendedCables != null) {
                Button(
                    onClick = { onApplyRecommendedCables?.invoke() },
                    colors = ButtonDefaults.buttonColors(containerColor = SolarTerracotta),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("conseils_apply_cables_btn")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Appliquer les sections souples conformes")
                }
            }
        }
    }
}
