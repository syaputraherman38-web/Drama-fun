package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Drama
import com.example.data.model.Episode
import com.example.data.model.WatchHistoryItem
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DramaDetailScreen(
    drama: Drama,
    episodes: List<Episode>,
    similarDramas: List<Drama>,
    isFavorite: Boolean,
    isUserVip: Boolean,
    watchProgress: WatchHistoryItem?,
    onBack: () -> Unit,
    onPlayEpisode: (Episode) -> Unit,
    onToggleFavorite: () -> Unit,
    onUpgradeVipClick: () -> Unit,
    onSimilarDramaClick: (Drama) -> Unit,
    onDownloadClick: (Episode) -> Unit
) {
    val context = LocalContext.current
    val numFormat = remember { NumberFormat.getNumberInstance(Locale("in", "ID")) }

    val primaryEpisode = remember(episodes, watchProgress) {
        if (watchProgress != null) {
            episodes.firstOrNull { it.id == watchProgress.episodeId } ?: episodes.firstOrNull()
        } else episodes.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Backdrop + Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                DramaPosterImage(
                    posterKey = drama.bannerKey,
                    contentDescription = drama.titleId,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to ObsidianBlack.copy(alpha = 0.45f),
                                    0.55f to ObsidianBlack.copy(alpha = 0.8f),
                                    1.0f to ObsidianBlack
                                )
                            )
                        )
                )

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.65f))
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    DramaPosterImage(
                        posterKey = drama.posterKey,
                        contentDescription = drama.titleId,
                        modifier = Modifier
                            .size(width = 110.dp, height = 156.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (drama.vipRequired) VipGoldBadge("VIP")
                            if (drama.demoContent) DemoContentBadge()
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = drama.titleId,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = drama.originalTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(15.dp))
                                Text(String.format("%.1f", drama.rating), color = ChampagneGold, style = MaterialTheme.typography.labelLarge)
                            }
                            Text("• ${drama.releaseYear}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("• ${drama.totalEpisodes} Eps", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Text(
                            text = "${numFormat.format(drama.viewCount)} ditonton • ${drama.airingStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Action Buttons
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { if (primaryEpisode != null) onPlayEpisode(primaryEpisode) },
                    enabled = primaryEpisode != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("detail_watch_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (watchProgress != null) "LANJUTKAN MENONTON (EPS ${watchProgress.episodeNumber})" else "TONTON SEKARANG",
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_favorite_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isFavorite) ImperialGold else SurfaceCardBorder)
                    ) {
                        Icon(
                            if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFavorite) CrimsonRed else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFavorite) "Difavoritkan" else "Favorit", color = TextPrimary, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Tonton drama China '${drama.titleId}' (${drama.originalTitle}) di aplikasi FUN DRAMA! Rating ${drama.rating}/10."
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Drama"))
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SurfaceCardBorder)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan", color = TextPrimary)
                    }

                    if (primaryEpisode?.downloadAllowed == true) {
                        OutlinedButton(
                            onClick = { onDownloadClick(primaryEpisode) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SurfaceCardBorder)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Unduh Episode", tint = ChampagneGold, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Genres, Synopsis & Cast
        item {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(drama.genres) { genre ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SurfaceObsidian,
                            border = BorderStroke(1.dp, SurfaceCardBorder)
                        ) {
                            Text(
                                text = genre,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                }
                Text("Sinopsis", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(drama.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, SurfaceCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pemeran: ${drama.cast.joinToString(", ").ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("Sutradara: ${drama.director}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("Subtitle: ${drama.availableSubtitles.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = ImperialGold)
                    }
                }
            }
        }

        // Episodes List
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Daftar Episode (${episodes.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (drama.vipRequired && !isUserVip) {
                    TextButton(onClick = onUpgradeVipClick) {
                        Text("Buka Semua dengan VIP", color = ChampagneGold)
                    }
                }
            }
        }

        items(episodes, key = { it.id }) { ep ->
            val locked = ep.vipOnly && !isUserVip
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .clickable {
                        if (locked) onUpgradeVipClick() else onPlayEpisode(ep)
                    }
                    .testTag("episode_item_${ep.episodeNumber}"),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, SurfaceCardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(width = 104.dp, height = 62.dp).clip(RoundedCornerShape(8.dp))) {
                        DramaPosterImage(
                            posterKey = ep.thumbnailKey,
                            contentDescription = ep.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBlack.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (locked) Icons.Filled.Lock else Icons.Filled.PlayCircleFilled,
                                contentDescription = if (locked) "Terkunci VIP" else "Putar",
                                tint = if (locked) ChampagneGold else TextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Episode ${ep.episodeNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            if (ep.vipOnly) VipGoldBadge("VIP")
                            else Text("GRATIS", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                        }
                        Text(
                            text = ep.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (ep.hasVideoSource) "${ep.durationSeconds / 60} mnt • Siap Diputar" else "Sumber video belum tersedia",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ep.hasVideoSource) TextMuted else AmberWarning
                        )
                    }
                }
            }
        }

        // Similar Dramas
        if (similarDramas.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                SectionHeader(title = "Rekomendasi Drama Serupa")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(similarDramas, key = { it.id }) { sim ->
                        DramaPosterCard(drama = sim, onClick = { onSimilarDramaClick(sim) })
                    }
                }
            }
        }
    }
}
