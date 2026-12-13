package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Drama
import com.example.ui.components.DramaPosterImage
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VipGoldBadge
import com.example.ui.state.RankingMetric
import com.example.ui.state.RankingPeriod
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun RankingScreen(
    dramas: List<Drama>,
    onDramaClick: (Drama) -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(RankingPeriod.WEEKLY) }
    var selectedMetric by remember { mutableStateOf(RankingMetric.MOST_WATCHED) }

    val rankedDramas = remember(dramas, selectedPeriod, selectedMetric) {
        when (selectedMetric) {
            RankingMetric.MOST_WATCHED -> dramas.sortedByDescending { it.viewCount * selectedPeriod.multiplier }
            RankingMetric.MOST_POPULAR -> dramas.sortedByDescending {
                (it.viewCount * 0.6 + it.favoriteCount * 4.0) * selectedPeriod.multiplier
            }
            RankingMetric.TOP_RATED -> dramas.sortedByDescending { it.rating }
            RankingMetric.MOST_FAVORITED -> dramas.sortedByDescending { it.favoriteCount * selectedPeriod.multiplier }
        }
    }

    val numFormat = remember { NumberFormat.getNumberInstance(Locale("in", "ID")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ImperialGold)
                Text("Peringkat Drama", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
            }
            Text(
                text = "Dihitung langsung dari metrik penayangan, rating, dan favorit katalog",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        // Period Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(RankingPeriod.entries) { period ->
                val active = selectedPeriod == period
                FilterChip(
                    selected = active,
                    onClick = { selectedPeriod = period },
                    label = { Text("Peringkat ${period.label}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonRed,
                        selectedLabelColor = TextPrimary,
                        containerColor = SurfaceObsidian,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Metric Filter
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(RankingMetric.entries) { metric ->
                val active = selectedMetric == metric
                Surface(
                    onClick = { selectedMetric = metric },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) GoldSoft else SurfaceObsidian,
                    border = BorderStroke(1.dp, if (active) ImperialGold else SurfaceCardBorder)
                ) {
                    Text(
                        text = metric.label,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
                        color = if (active) ChampagneGold else TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (rankedDramas.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.EmojiEvents,
                title = "Belum ada data peringkat",
                subtitle = "Katalog drama akan muncul di sini setelah tersedia."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(rankedDramas, key = { _, d -> d.id }) { index, drama ->
                    val rank = index + 1
                    val rankColor = when (rank) {
                        1 -> ChampagneGold
                        2 -> Color(0xFFD1D5DB)
                        3 -> Color(0xFFCD7F32)
                        else -> TextMuted
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDramaClick(drama) },
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, if (rank <= 3) rankColor.copy(alpha = 0.45f) else SurfaceCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (rank <= 3) rankColor.copy(alpha = 0.2f) else SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#$rank",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = rankColor
                                )
                            }

                            DramaPosterImage(
                                posterKey = drama.posterKey,
                                contentDescription = drama.titleId,
                                modifier = Modifier
                                    .size(width = 64.dp, height = 88.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = drama.titleId,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (drama.vipRequired) VipGoldBadge()
                                }
                                Text(
                                    text = "${drama.categoryPrimary} • ${drama.releaseYear} • ${drama.totalEpisodes} Eps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(14.dp))
                                        Text(String.format("%.1f", drama.rating), style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Filled.Visibility, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                                        Text(
                                            numFormat.format((drama.viewCount * selectedPeriod.multiplier).toLong()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = CrimsonRed, modifier = Modifier.size(14.dp))
                                        Text(
                                            numFormat.format((drama.favoriteCount * selectedPeriod.multiplier).toLong()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
