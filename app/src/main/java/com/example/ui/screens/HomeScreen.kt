package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    userProfile: UserProfile?,
    dramas: List<Drama>,
    favorites: List<FavoriteItem>,
    watchHistory: List<WatchHistoryItem>,
    unreadNotificationsCount: Int,
    globalSettings: GlobalSettings,
    isUsingSeededFirestoreCatalog: Boolean,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onVipClick: () -> Unit,
    onProfileClick: () -> Unit,
    onDramaClick: (Drama) -> Unit,
    onWatchNowClick: (Drama) -> Unit,
    onToggleFavorite: (Drama) -> Unit,
    onSeeAllCategory: (String) -> Unit
) {
    val featuredDramas = remember(dramas) {
        dramas.filter { it.featured }.ifEmpty { dramas.take(4) }
    }
    val pagerState = rememberPagerState(pageCount = { featuredDramas.size.coerceAtLeast(1) })

    LaunchedEffect(featuredDramas.size) {
        if (featuredDramas.size > 1) {
            while (true) {
                delay(5000L)
                val next = (pagerState.currentPage + 1) % featuredDramas.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val recommended = remember(dramas, favorites) {
        val favCats = favorites.map { it.categoryPrimary }.toSet()
        if (favCats.isEmpty()) dramas.sortedByDescending { it.rating }.take(10)
        else (dramas.filter { it.categoryPrimary in favCats } + dramas.sortedByDescending { it.rating })
            .distinctBy { it.id }.take(10)
    }
    val popular = remember(dramas) { dramas.sortedByDescending { it.viewCount }.take(10) }
    val newest = remember(dramas) { dramas.sortedByDescending { it.releaseYear * 100 - it.sortOrder }.take(10) }
    val trending = remember(dramas) { dramas.filter { it.trending }.ifEmpty { popular }.take(10) }

    fun byGenre(tag: String): List<Drama> =
        dramas.filter {
            it.categoryPrimary.equals(tag, ignoreCase = true) ||
                it.genres.any { g -> g.contains(tag, ignoreCase = true) }
        }

    val sections = remember(dramas, recommended, popular, newest, trending) {
        listOf(
            "Rekomendasi Untuk Anda" to ("Semua" to recommended),
            "Drama Terpopuler" to ("Terpopuler" to popular),
            "Drama Terbaru" to ("Terbaru" to newest),
            "Drama Sedang Trending" to ("Trending" to trending),
            "Drama Romantis" to ("Romantis" to byGenre("Romantis")),
            "Drama Balas Dendam" to ("Balas Dendam" to byGenre("Balas Dendam")),
            "Drama CEO dan Miliarder" to ("CEO" to byGenre("CEO")),
            "Drama Kerajaan China" to ("Kerajaan" to byGenre("Kerajaan")),
            "Drama Keluarga" to ("Keluarga" to byGenre("Keluarga")),
            "Drama Modern" to ("Modern" to byGenre("Modern")),
            "Drama Action" to ("Action" to byGenre("Action")),
            "Drama Fantasi dan Kultivasi" to ("Fantasi" to byGenre("Fantasi")),
            "Drama Pendek" to ("Drama Pendek" to byGenre("Drama Pendek"))
        ).filter { it.second.second.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FunDramaLogo(compact = true)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Cari Drama", tint = TextPrimary)
                    }
                    Box {
                        IconButton(
                            onClick = onNotificationsClick,
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = "Notifikasi", tint = TextPrimary)
                        }
                        if (unreadNotificationsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonRed)
                            )
                        }
                    }
                    Surface(
                        onClick = onVipClick,
                        shape = RoundedCornerShape(10.dp),
                        color = GoldSoft,
                        border = BorderStroke(1.dp, ImperialGold),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("home_vip_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.WorkspacePremium,
                                contentDescription = "VIP",
                                tint = ChampagneGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (userProfile?.vipActive == true) "VIP AKTIF" else "VIP",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChampagneGold
                            )
                        }
                    }
                    IconButton(
                        onClick = onProfileClick,
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        if (!userProfile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userProfile?.photoUrl,
                                contentDescription = "Profil Pengguna",
                                modifier = Modifier.size(28.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Filled.AccountCircle, contentDescription = "Profil Pengguna", tint = TextPrimary)
                        }
                    }
                }
            }
        }

        // Announcement Banner or Maintenance Notice
        if (globalSettings.maintenanceMode) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = AmberWarning.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AmberWarning)
                ) {
                    Text(
                        text = "Mode Pemeliharaan: Beberapa layanan sedang ditingkatkan oleh Admin.",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
            }
        } else if (globalSettings.announcement.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, SurfaceCardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = globalSettings.announcement,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!isUsingSeededFirestoreCatalog) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = GoldSoft,
                    border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Mode Katalog DEMO: Metadata & stream uji coba legal aktif hingga Admin menyinkronkan API resmi.",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                }
            }
        }

        // Hero Banner Carousel
        item {
            if (featuredDramas.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIndex ->
                        val hero = featuredDramas[pageIndex]
                        val isFav = favorites.any { it.dramaId == hero.id }
                        HeroDramaBanner(
                            drama = hero,
                            isFavorite = isFav,
                            onCardClick = { onDramaClick(hero) },
                            onWatchNow = { onWatchNowClick(hero) },
                            onToggleFavorite = { onToggleFavorite(hero) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(featuredDramas.size) { idx ->
                            val active = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(6.dp)
                                    .width(if (active) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) CrimsonRed else SurfaceCardBorder)
                            )
                        }
                    }
                }
            }
        }

        // Continue Watching Carousel (if any)
        if (watchHistory.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                SectionHeader(title = "Lanjutkan Menonton")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(watchHistory, key = { it.dramaId }) { hist ->
                        val drama = dramas.firstOrNull { it.id == hist.dramaId }
                        Surface(
                            modifier = Modifier
                                .width(220.dp)
                                .clickable { if (drama != null) onWatchNowClick(drama) },
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceObsidian,
                            border = BorderStroke(1.dp, SurfaceCardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DramaPosterImage(
                                    posterKey = hist.posterKey,
                                    contentDescription = hist.dramaTitle,
                                    modifier = Modifier
                                        .size(width = 54.dp, height = 74.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hist.dramaTitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Eps ${hist.episodeNumber}: ${hist.episodeTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ImperialGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { hist.progressFraction },
                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                        color = CrimsonRed,
                                        trackColor = SurfaceCardBorder
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // All 13 Curated Drama Sections
        items(sections, key = { it.first }) { (sectionTitle, pair) ->
            val (categoryFilterKey, list) = pair
            Spacer(modifier = Modifier.height(14.dp))
            SectionHeader(
                title = sectionTitle,
                onSeeAllClick = { onSeeAllCategory(categoryFilterKey) }
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { "${sectionTitle}_${it.id}" }) { drama ->
                    DramaPosterCard(
                        drama = drama,
                        onClick = { onDramaClick(drama) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroDramaBanner(
    drama: Drama,
    isFavorite: Boolean,
    onCardClick: () -> Unit,
    onWatchNow: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clickable(onClick = onCardClick)
            .testTag("hero_banner_${drama.id}"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SurfaceCardBorder),
        color = SurfaceObsidian
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                                0.0f to ObsidianBlack.copy(alpha = 0.15f),
                                0.45f to ObsidianBlack.copy(alpha = 0.65f),
                                0.85f to ObsidianBlack.copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (drama.vipRequired) VipGoldBadge("VIP EKSKLUSIF")
                if (drama.demoContent) DemoContentBadge()
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    drama.genres.take(3).forEach { genre ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceElevated.copy(alpha = 0.88f)
                        ) {
                            Text(
                                text = genre,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                    Text(
                        text = "• ${drama.totalEpisodes} Episode",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = drama.titleId,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 22.sp),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = drama.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onWatchNow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_watch_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("TONTON SEKARANG", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_favorite_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isFavorite) ImperialGold else SurfaceCardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SurfaceObsidian.copy(alpha = 0.75f),
                            contentColor = if (isFavorite) ChampagneGold else TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) "Hapus dari Favorit" else "Tambahkan ke Favorit",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isFavorite) "FAVORIT" else "+ FAVORIT", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
