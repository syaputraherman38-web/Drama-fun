package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Drama
import com.example.data.seed.DemoCatalogSeeder
import com.example.ui.components.DramaPosterCard
import com.example.ui.components.EmptyStateView
import com.example.ui.state.CatalogSortMode
import com.example.ui.theme.*

@Composable
fun CategoryExploreScreen(
    dramas: List<Drama>,
    selectedCategory: String,
    sortMode: CatalogSortMode,
    onSelectCategory: (String) -> Unit,
    onSelectSortMode: (CatalogSortMode) -> Unit,
    onOpenSearch: () -> Unit,
    onDramaClick: (Drama) -> Unit
) {
    val allCategories = remember { listOf("Semua") + DemoCatalogSeeder.dramaCategories }
    var visibleLimit by remember(selectedCategory, sortMode) { mutableIntStateOf(6) }
    val paginated = remember(dramas, visibleLimit) { dramas.take(visibleLimit) }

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
            Text("Kategori Drama", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
            IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("category_search_button")) {
                Icon(Icons.Filled.Search, contentDescription = "Cari Drama", tint = TextPrimary)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(allCategories) { cat ->
                val selected = selectedCategory.equals(cat, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonRed,
                        selectedLabelColor = TextPrimary,
                        containerColor = SurfaceObsidian,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = SurfaceCardBorder,
                        selectedBorderColor = CrimsonRed
                    )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Urutkan:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            CatalogSortMode.entries.forEach { mode ->
                val active = sortMode == mode
                Surface(
                    onClick = { onSelectSortMode(mode) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) GoldSoft else SurfaceObsidian,
                    border = BorderStroke(1.dp, if (active) ImperialGold else SurfaceCardBorder)
                ) {
                    Text(
                        text = mode.label,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
                        color = if (active) ChampagneGold else TextSecondary
                    )
                }
            }
        }

        if (paginated.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.MovieFilter,
                title = "Belum ada drama pada kategori ini",
                subtitle = "Coba pilih kategori lain atau hapus filter pencarian."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(paginated, key = { it.id }) { drama ->
                    DramaPosterCard(
                        drama = drama,
                        onClick = { onDramaClick(drama) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (visibleLimit < dramas.size) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        OutlinedButton(
                            onClick = { visibleLimit += 6 },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            border = BorderStroke(1.dp, ImperialGold),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ChampagneGold)
                        ) {
                            Text("Muat Lebih Banyak (${dramas.size - visibleLimit} lagi)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    query: String,
    selectedYear: Int?,
    minRating: Double,
    sortMode: CatalogSortMode,
    results: List<Drama>,
    onQueryChange: (String) -> Unit,
    onYearChange: (Int?) -> Unit,
    onMinRatingChange: (Double) -> Unit,
    onSortModeChange: (CatalogSortMode) -> Unit,
    onBack: () -> Unit,
    onDramaClick: (Drama) -> Unit
) {
    var showFilters by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Cari judul, aktor, atau genre...", color = TextMuted) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ImperialGold) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Hapus", tint = TextSecondary)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input_field"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonRed,
                    unfocusedBorderColor = SurfaceCardBorder,
                    focusedContainerColor = SurfaceObsidian,
                    unfocusedContainerColor = SurfaceObsidian,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            IconButton(onClick = { showFilters = !showFilters }) {
                Icon(
                    Icons.Filled.FilterList,
                    contentDescription = "Filter Lanjutan",
                    tint = if (showFilters || selectedYear != null || minRating > 0.0) ImperialGold else TextPrimary
                )
            }
        }

        if (showFilters) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, SurfaceCardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Filter Tahun Rilis", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val years = listOf<Int?>(null, 2026, 2025, 2024)
                        items(years) { yr ->
                            FilterChip(
                                selected = selectedYear == yr,
                                onClick = { onYearChange(yr) },
                                label = { Text(yr?.toString() ?: "Semua Tahun") }
                            )
                        }
                    }
                    Text("Minimal Rating", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.0 to "Semua", 8.5 to "8.5+", 9.0 to "9.0+").forEach { (r, label) ->
                            FilterChip(
                                selected = minRating == r,
                                onClick = { onMinRatingChange(r) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("Urutkan", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CatalogSortMode.entries.forEach { m ->
                            FilterChip(
                                selected = sortMode == m,
                                onClick = { onSortModeChange(m) },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "${results.size} drama ditemukan",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )

        if (results.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.Search,
                title = "Drama tidak ditemukan",
                subtitle = "Coba kata kunci judul Indonesia, nama pemeran, atau ubah filter tahun dan rating."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { it.id }) { drama ->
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
