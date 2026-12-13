package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Drama
import com.example.data.model.FavoriteItem
import com.example.data.model.WatchHistoryItem
import com.example.ui.components.DramaPosterCard
import com.example.ui.components.DramaPosterImage
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.*

@Composable
fun FavoritesScreen(
    favorites: List<FavoriteItem>,
    dramas: List<Drama>,
    onDramaClick: (Drama) -> Unit,
    onOpenHistory: () -> Unit,
    onExploreCatalog: () -> Unit
) {
    val favoriteDramas = favorites.map { fav ->
        dramas.firstOrNull { it.id == fav.dramaId } ?: Drama(
            id = fav.dramaId,
            titleId = fav.dramaTitle,
            posterKey = fav.posterKey,
            categoryPrimary = fav.categoryPrimary,
            rating = fav.rating
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Daftar Favorit", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
            OutlinedButton(
                onClick = onOpenHistory,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SurfaceCardBorder)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Riwayat", color = TextPrimary)
            }
        }

        if (favoriteDramas.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.FavoriteBorder,
                title = "Daftar Favorit Masih Kosong",
                subtitle = "Tambahkan drama favorit Anda agar mudah ditemukan dan disinkronkan di semua perangkat.",
                actionLabel = "Jelajahi Katalog",
                onAction = onExploreCatalog
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(favoriteDramas, key = { it.id }) { drama ->
                    DramaPosterCard(
                        drama = drama,
                        onClick = { onDramaClick(drama) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun WatchHistoryScreen(
    history: List<WatchHistoryItem>,
    dramas: List<Drama>,
    onBack: () -> Unit,
    onContinueDrama: (Drama) -> Unit,
    onDeleteHistory: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
            }
            Text("Riwayat Menonton", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        if (history.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.History,
                title = "Belum Ada Riwayat Menonton",
                subtitle = "Posisi episode terakhir Anda akan tersimpan otomatis saat menonton drama."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(history, key = { it.dramaId }) { item ->
                    val drama = dramas.firstOrNull { it.id == item.dramaId }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (drama != null) onContinueDrama(drama) },
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, SurfaceCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DramaPosterImage(
                                posterKey = item.posterKey,
                                contentDescription = item.dramaTitle,
                                modifier = Modifier
                                    .size(width = 64.dp, height = 88.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.dramaTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Episode ${item.episodeNumber} • ${item.episodeTitle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ChampagneGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { item.progressFraction },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = CrimsonRed,
                                    trackColor = SurfaceCardBorder
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = CrimsonRed, modifier = Modifier.size(16.dp))
                                    Text("Lanjutkan Menonton", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                            IconButton(onClick = { onDeleteHistory(item.dramaId) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus riwayat", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
