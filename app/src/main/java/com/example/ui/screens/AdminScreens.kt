package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.data.seed.DemoCatalogSeeder
import com.example.ui.components.VipGoldBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminSection(val label: String) {
    STATS("Dashboard"),
    DRAMAS("Manajemen Drama"),
    EPISODES("Episode & Stream"),
    PAYMENTS("Pembayaran"),
    USERS("Pengguna"),
    API("API Provider"),
    SETTINGS("Pengaturan & Audit")
}

@Composable
fun AdminAuthScreen(
    isAdminEligible: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onVerifyPasscode: (String) -> Unit,
    onBack: () -> Unit
) {
    var passcode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
            shape = RoundedCornerShape(20.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(48.dp))
                }

                Text("Gerbang Administrator", style = MaterialTheme.typography.titleLarge, color = TextPrimary)

                if (!isAdminEligible) {
                    Text(
                        text = "Akses ditolak. Akun Anda tidak memiliki otorisasi administrator untuk membuka panel ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralError
                    )
                    Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated)) {
                        Text("Kembali ke Aplikasi", color = TextPrimary)
                    }
                } else {
                    Text(
                        text = "Masukkan kode akses rahasia pemilik aplikasi untuk membuka sesi panel admin (sesi otomatis berakhir dalam 15 menit).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it },
                        label = { Text("Kode Akses Admin (min. 6 karakter)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_passcode_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(errorMessage, color = CoralError, style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = { onVerifyPasscode(passcode) },
                        enabled = !isLoading && passcode.length >= 6,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_login_submit"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                    ) {
                        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("Verifikasi & Masuk Panel Admin", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    dramas: List<Drama>,
    selectedEpisodes: List<Episode>,
    users: List<UserProfile>,
    transactions: List<VipTransaction>,
    apiProvider: ApiProviderSettings,
    globalSettings: GlobalSettings,
    auditLogs: List<AuditLog>,
    onSelectDramaForEpisodes: (String) -> Unit,
    onSaveDrama: (Drama, Boolean) -> Unit,
    onDeleteDrama: (Drama) -> Unit,
    onSaveEpisode: (String, Episode, String?, String?, String?, String?) -> Unit,
    onSeedDemoCatalog: () -> Unit,
    onApproveTx: (VipTransaction) -> Unit,
    onRejectTx: (VipTransaction, String) -> Unit,
    onUpdateUserVip: (UserProfile, VipTier, Int, AccountStatus) -> Unit,
    onSaveAndTestApi: (String, String, String, Boolean, Int, Boolean) -> Unit,
    onSyncApiCatalog: (String, String) -> Unit,
    onSaveGlobalSettings: (String, Boolean, String) -> Unit,
    onRotateAdminPasscode: (String) -> Unit,
    onLogoutAdmin: () -> Unit,
    onBackToApp: () -> Unit
) {
    var activeSection by remember { mutableStateOf(AdminSection.STATS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
    ) {
        // Admin Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceObsidian)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToApp) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Keluar Panel", tint = TextPrimary)
                }
                Column {
                    Text("PANEL ADMIN FUN DRAMA", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Text("RBAC Terverifikasi • Sesi Aman", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                }
            }
            IconButton(onClick = onLogoutAdmin) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Kunci Sesi Admin", tint = CoralError)
            }
        }

        // Navigation Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdminSection.entries) { section ->
                val selected = activeSection == section
                FilterChip(
                    selected = selected,
                    onClick = { activeSection = section },
                    label = { Text(section.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonRed,
                        selectedLabelColor = TextPrimary,
                        containerColor = SurfaceObsidian,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        HorizontalDivider(color = SurfaceCardBorder)

        when (activeSection) {
            AdminSection.STATS -> AdminStatsView(dramas, users, transactions)
            AdminSection.DRAMAS -> AdminDramaManagementView(dramas, onSaveDrama, onDeleteDrama, onSeedDemoCatalog)
            AdminSection.EPISODES -> AdminEpisodeManagementView(dramas, selectedEpisodes, onSelectDramaForEpisodes, onSaveEpisode)
            AdminSection.PAYMENTS -> AdminPaymentsView(transactions, onApproveTx, onRejectTx)
            AdminSection.USERS -> AdminUsersView(users, onUpdateUserVip)
            AdminSection.API -> AdminApiProviderView(apiProvider, onSaveAndTestApi, onSyncApiCatalog)
            AdminSection.SETTINGS -> AdminSettingsAndLogsView(globalSettings, auditLogs, onSaveGlobalSettings, onRotateAdminPasscode)
        }
    }
}

@Composable
private fun AdminStatsView(
    dramas: List<Drama>,
    users: List<UserProfile>,
    transactions: List<VipTransaction>
) {
    val now = System.currentTimeMillis()
    val threeDaysMs = 3 * 86_400_000L
    val vipCount = users.count { it.vipActive }
    val expiringSoon = users.count {
        it.vipActive && it.vipExpiresAt != null && (it.vipExpiresAt.toDate().time - now) in 1..threeDaysMs
    }
    val activeUsers = users.count { AccountStatus.fromRaw(it.accountStatus) == AccountStatus.ACTIVE }
    val pendingTx = transactions.count {
        it.statusEnum == TransactionStatus.MENUNGGU_PEMBAYARAN || it.statusEnum == TransactionStatus.MENUNGGU_VERIFIKASI
    }
    val successTx = transactions.filter { it.statusEnum == TransactionStatus.BERHASIL }
    val weekRevenue = successTx.filter { (it.verifiedAt?.toDate()?.time ?: 0L) >= now - 7 * 86_400_000L }.sumOf { it.amountIdr }
    val monthRevenue = successTx.filter { (it.verifiedAt?.toDate()?.time ?: 0L) >= now - 30 * 86_400_000L }.sumOf { it.amountIdr }
    val yearRevenue = successTx.filter { (it.verifiedAt?.toDate()?.time ?: 0L) >= now - 365 * 86_400_000L }.sumOf { it.amountIdr }
    val totalViews = dramas.sumOf { it.viewCount }
    val totalEpisodes = dramas.sumOf { it.totalEpisodes }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Statistik Real-Time Database", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminStatTile("Total Pengguna", "${users.size} ($activeUsers aktif)", Modifier.weight(1f))
                AdminStatTile("Pelanggan VIP", "$vipCount ($expiringSoon hampir habis)", Modifier.weight(1f), highlightGold = true)
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminStatTile("Total Drama", "${dramas.size} judul ($totalEpisodes eps)", Modifier.weight(1f))
                AdminStatTile("Total Penonton", "$totalViews", Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminStatTile("Total Transaksi", "${transactions.size}", Modifier.weight(1f))
                AdminStatTile("Menunggu Verifikasi", "$pendingTx", Modifier.weight(1f), highlightRed = pendingTx > 0)
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Pendapatan VIP Terverifikasi", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RevenueRow("Pendapatan Mingguan (7h)", formatIdr(weekRevenue))
                    RevenueRow("Pendapatan Bulanan (30h)", formatIdr(monthRevenue))
                    RevenueRow("Pendapatan Tahunan (365h)", formatIdr(yearRevenue))
                }
            }
        }
    }
}

@Composable
private fun AdminStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightGold: Boolean = false,
    highlightRed: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SurfaceObsidian,
        border = BorderStroke(
            1.dp,
            when {
                highlightRed -> CrimsonRed
                highlightGold -> ImperialGold
                else -> SurfaceCardBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = if (highlightGold) ChampagneGold else if (highlightRed) CrimsonRed else TextPrimary
            )
        }
    }
}

@Composable
private fun RevenueRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = EmeraldSuccess)
    }
}

@Composable
private fun AdminDramaManagementView(
    dramas: List<Drama>,
    onSaveDrama: (Drama, Boolean) -> Unit,
    onDeleteDrama: (Drama) -> Unit,
    onSeedDemoCatalog: () -> Unit
) {
    var editingDrama by remember { mutableStateOf<Drama?>(null) }
    var isNewDrama by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        isNewDrama = true
                        editingDrama = Drama()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Drama")
                }
                OutlinedButton(
                    onClick = onSeedDemoCatalog,
                    border = BorderStroke(1.dp, ImperialGold)
                ) {
                    Text("Sync Demo", color = ChampagneGold)
                }
            }
        }

        items(dramas, key = { it.id }) { drama ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, SurfaceCardBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(drama.titleId, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (drama.vipRequired) VipGoldBadge()
                        }
                        Text("${drama.categoryPrimary} • ${drama.totalEpisodes} Eps • Rating ${drama.rating}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Row {
                        IconButton(onClick = {
                            isNewDrama = false
                            editingDrama = drama
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = ChampagneGold)
                        }
                        IconButton(onClick = { onDeleteDrama(drama) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = CoralError)
                        }
                    }
                }
            }
        }
    }

    editingDrama?.let { target ->
        var titleId by remember(target) { mutableStateOf(target.titleId) }
        var originalTitle by remember(target) { mutableStateOf(target.originalTitle) }
        var category by remember(target) { mutableStateOf(target.categoryPrimary) }
        var desc by remember(target) { mutableStateOf(target.description) }
        var castText by remember(target) { mutableStateOf(target.cast.joinToString(", ")) }
        var totalEps by remember(target) { mutableStateOf(target.totalEpisodes.toString()) }
        var posterUrl by remember(target) { mutableStateOf(target.posterKey) }
        var vipReq by remember(target) { mutableStateOf(target.vipRequired) }
        var featured by remember(target) { mutableStateOf(target.featured) }
        var trending by remember(target) { mutableStateOf(target.trending) }

        AlertDialog(
            onDismissRequest = { editingDrama = null },
            containerColor = SurfaceObsidian,
            title = { Text(if (isNewDrama) "Tambah Drama Baru" else "Edit Drama", color = TextPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = titleId, onValueChange = { titleId = it }, label = { Text("Judul Indonesia") })
                    OutlinedTextField(value = originalTitle, onValueChange = { originalTitle = it }, label = { Text("Judul Asli Mandarin") })
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori Utama (${DemoCatalogSeeder.dramaCategories.joinToString("/")})") })
                    OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Poster Key / URL HTTPS") })
                    OutlinedTextField(value = castText, onValueChange = { castText = it }, label = { Text("Pemeran (pisah koma)") })
                    OutlinedTextField(value = totalEps, onValueChange = { totalEps = it }, label = { Text("Total Episode") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") }, maxLines = 3)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = vipReq, onCheckedChange = { vipReq = it })
                        Text("Drama VIP", color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = featured, onCheckedChange = { featured = it })
                        Text("Drama Unggulan (Hero)", color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = trending, onCheckedChange = { trending = it })
                        Text("Sedang Trending", color = TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updated = target.copy(
                        titleId = titleId.ifBlank { "Drama Baru" },
                        originalTitle = originalTitle.ifBlank { titleId },
                        categoryPrimary = category.ifBlank { "Romantis" },
                        genres = listOf(category.ifBlank { "Romantis" }),
                        posterKey = posterUrl.ifBlank { "img_poster_ceo" },
                        thumbnailKey = posterUrl.ifBlank { "img_poster_ceo" },
                        description = desc.ifBlank { "Sinopsis drama." },
                        cast = castText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        totalEpisodes = totalEps.toIntOrNull() ?: 12,
                        vipRequired = vipReq,
                        featured = featured,
                        trending = trending,
                        demoContent = false
                    )
                    onSaveDrama(updated, isNewDrama)
                    editingDrama = null
                }) { Text("Simpan", color = ChampagneGold) }
            },
            dismissButton = {
                TextButton(onClick = { editingDrama = null }) { Text("Batal", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun AdminEpisodeManagementView(
    dramas: List<Drama>,
    episodes: List<Episode>,
    onSelectDrama: (String) -> Unit,
    onSaveEpisode: (String, Episode, String?, String?, String?, String?) -> Unit
) {
    var selectedDrama by remember(dramas) { mutableStateOf(dramas.firstOrNull()) }
    var editingEp by remember { mutableStateOf<Episode?>(null) }

    LaunchedEffect(selectedDrama?.id) {
        selectedDrama?.id?.let(onSelectDrama)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pilih Drama:", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(dramas, key = { it.id }) { d ->
                FilterChip(
                    selected = selectedDrama?.id == d.id,
                    onClick = { selectedDrama = d },
                    label = { Text(d.titleId, maxLines = 1) }
                )
            }
        }

        Button(
            onClick = {
                val nextNum = (episodes.maxOfOrNull { it.episodeNumber } ?: 0) + 1
                editingEp = Episode(
                    id = "ep_$nextNum",
                    dramaId = selectedDrama?.id ?: "",
                    episodeNumber = nextNum,
                    title = "Episode $nextNum"
                )
            },
            enabled = selectedDrama != null,
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tambah Episode")
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(episodes, key = { it.id }) { ep ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, SurfaceCardBorder),
                    modifier = Modifier.fillMaxWidth().clickable { editingEp = ep }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Eps ${ep.episodeNumber}: ${ep.title}", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (ep.hasVideoSource) "Sumber video aktif" else "Belum ada stream URL",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ep.hasVideoSource) EmeraldSuccess else AmberWarning
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (ep.vipOnly) VipGoldBadge()
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Episode", tint = ChampagneGold)
                        }
                    }
                }
            }
        }
    }

    val dramaTarget = selectedDrama
    if (editingEp != null && dramaTarget != null) {
        val ep = editingEp!!
        var title by remember(ep) { mutableStateOf(ep.title) }
        var epNum by remember(ep) { mutableStateOf(ep.episodeNumber.toString()) }
        var hlsUrl by remember(ep) { mutableStateOf("") }
        var mp4Url by remember(ep) { mutableStateOf("") }
        var subIdUrl by remember(ep) { mutableStateOf("") }
        var subEnUrl by remember(ep) { mutableStateOf("") }
        var vipOnly by remember(ep) { mutableStateOf(ep.vipOnly) }
        var downloadAllowed by remember(ep) { mutableStateOf(ep.downloadAllowed) }

        AlertDialog(
            onDismissRequest = { editingEp = null },
            containerColor = SurfaceObsidian,
            title = { Text("Kelola Episode ${ep.episodeNumber}", color = TextPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = epNum, onValueChange = { epNum = it }, label = { Text("Nomor Episode") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Episode") })
                    OutlinedTextField(value = hlsUrl, onValueChange = { hlsUrl = it }, label = { Text("URL Stream HLS (.m3u8)") })
                    OutlinedTextField(value = mp4Url, onValueChange = { mp4Url = it }, label = { Text("URL Stream MP4 (opsional)") })
                    OutlinedTextField(value = subIdUrl, onValueChange = { subIdUrl = it }, label = { Text("URL Subtitle Indonesia (.vtt)") })
                    OutlinedTextField(value = subEnUrl, onValueChange = { subEnUrl = it }, label = { Text("URL Subtitle English (.vtt)") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = vipOnly, onCheckedChange = { vipOnly = it })
                        Text("Kunci Khusus VIP", color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = downloadAllowed, onCheckedChange = { downloadAllowed = it })
                        Text("Izinkan Unduh", color = TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updatedEp = ep.copy(
                        episodeNumber = epNum.toIntOrNull() ?: ep.episodeNumber,
                        title = title.ifBlank { "Episode $epNum" },
                        vipOnly = vipOnly,
                        downloadAllowed = downloadAllowed
                    )
                    onSaveEpisode(dramaTarget.id, updatedEp, hlsUrl.ifBlank { null }, mp4Url.ifBlank { null }, subIdUrl.ifBlank { null }, subEnUrl.ifBlank { null })
                    editingEp = null
                }) { Text("Simpan", color = ChampagneGold) }
            },
            dismissButton = {
                TextButton(onClick = { editingEp = null }) { Text("Batal", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun AdminPaymentsView(
    transactions: List<VipTransaction>,
    onApproveTx: (VipTransaction) -> Unit,
    onRejectTx: (VipTransaction, String) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("in", "ID")) }
    var rejectTarget by remember { mutableStateOf<VipTransaction?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (transactions.isEmpty()) {
            item { Text("Belum ada transaksi masuk.", color = TextSecondary) }
        }
        items(transactions, key = { it.id }) { tx ->
            val canVerify = tx.statusEnum == TransactionStatus.MENUNGGU_PEMBAYARAN ||
                tx.statusEnum == TransactionStatus.MENUNGGU_VERIFIKASI
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, if (canVerify) ImperialGold else SurfaceCardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tx.transactionCode, style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                        Text(tx.statusEnum.labelId, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                    Text("${tx.userName} (${tx.userEmail})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("${tx.planName} • ${formatIdr(tx.amountIdr)} • ${tx.durationDays} hari", color = ChampagneGold)
                    if (!tx.proofNote.isNullOrBlank()) {
                        Text("Catatan: ${tx.proofNote}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    tx.proofPreviewBase64?.let { b64 ->
                        val bmp = remember(b64) {
                            runCatching {
                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }.getOrNull()
                        }
                        bmp?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = "Bukti Pembayaran",
                                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    tx.createdAt?.let {
                        Text("Dibuat: ${dateFormat.format(it.toDate())}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    if (!tx.verifiedBy.isNullOrBlank()) {
                        Text("Diverifikasi oleh: ${tx.verifiedBy}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                    }
                    if (canVerify) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveTx(tx) },
                                modifier = Modifier.weight(1f).testTag("admin_approve_tx_${tx.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = ObsidianBlack)
                            ) {
                                Text("Setujui & Aktifkan VIP", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    rejectTarget = tx
                                    rejectReason = ""
                                },
                                modifier = Modifier.weight(0.6f),
                                border = BorderStroke(1.dp, CoralError)
                            ) {
                                Text("Tolak", color = CoralError)
                            }
                        }
                    }
                }
            }
        }
    }

    rejectTarget?.let { tx ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = SurfaceObsidian,
            title = { Text("Tolak ${tx.transactionCode}", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Alasan penolakan") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRejectTx(tx, rejectReason)
                    rejectTarget = null
                }) { Text("Tolak Transaksi", color = CoralError) }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Batal", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun AdminUsersView(
    users: List<UserProfile>,
    onUpdateUserVip: (UserProfile, VipTier, Int, AccountStatus) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }

    val filtered = remember(users, search) {
        if (search.isBlank()) users
        else users.filter {
            it.displayName.contains(search, ignoreCase = true) ||
                it.email.contains(search, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Cari nama atau email pengguna") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.userId }) { user ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, SurfaceCardBorder),
                    modifier = Modifier.fillMaxWidth().clickable { editingUser = user }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(user.email, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("Status: ${user.accountStatus}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        VipGoldBadge(if (user.vipActive) user.tierEnum.labelId else "GRATIS")
                    }
                }
            }
        }
    }

    editingUser?.let { u ->
        var selectedTier by remember(u) { mutableStateOf(u.tierEnum) }
        var daysText by remember(u) { mutableStateOf("30") }
        var blocked by remember(u) { mutableStateOf(AccountStatus.fromRaw(u.accountStatus) == AccountStatus.BLOCKED) }

        AlertDialog(
            onDismissRequest = { editingUser = null },
            containerColor = SurfaceObsidian,
            title = { Text("Kelola ${u.displayName}", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pilih Paket VIP Manual (dicatat di Audit Log):", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VipTier.entries) { tier ->
                            FilterChip(
                                selected = selectedTier == tier,
                                onClick = { selectedTier = tier },
                                label = { Text(tier.labelId) }
                            )
                        }
                    }
                    if (selectedTier != VipTier.FREE) {
                        OutlinedTextField(value = daysText, onValueChange = { daysText = it }, label = { Text("Durasi Aktif (hari)") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = blocked, onCheckedChange = { blocked = it })
                        Text("Blokir Akun Pengguna", color = CoralError)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateUserVip(
                        u,
                        selectedTier,
                        daysText.toIntOrNull() ?: 30,
                        if (blocked) AccountStatus.BLOCKED else AccountStatus.ACTIVE
                    )
                    editingUser = null
                }) { Text("Simpan", color = ChampagneGold) }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Batal", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun AdminApiProviderView(
    current: ApiProviderSettings,
    onSaveAndTest: (String, String, String, Boolean, Int, Boolean) -> Unit,
    onSyncCatalog: (String, String) -> Unit
) {
    var providerName by remember(current) { mutableStateOf(current.providerName) }
    var baseUrl by remember(current) { mutableStateOf(current.baseUrl) }
    var rawApiKey by remember { mutableStateOf("") } // Never pre-populated with stored secret
    var enabled by remember(current) { mutableStateOf(current.enabled) }
    var cacheTtl by remember(current) { mutableStateOf(current.cacheTtlMinutes.toString()) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Integrasi API Penyedia Drama Resmi", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(
            "Nilai API key rahasia tidak pernah ditampilkan kembali secara utuh setelah disimpan.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, SurfaceCardBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Status Koneksi: ${current.lastSyncStatus}", color = ChampagneGold)
                if (current.keyMasked.isNotBlank()) {
                    Text("API Key Tersimpan: ${current.keyMasked}", color = EmeraldSuccess, style = MaterialTheme.typography.labelSmall)
                }
                if (current.lastErrorLog.isNotBlank()) {
                    Text("Log Error Terakhir: ${current.lastErrorLog}", color = CoralError, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        OutlinedTextField(value = providerName, onValueChange = { providerName = it }, label = { Text("Nama Provider") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Endpoint HTTPS (DRAMA_API_BASE_URL)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = rawApiKey,
            onValueChange = { rawApiKey = it },
            label = { Text("API Key Baru (kosongkan jika tidak diubah)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = cacheTtl, onValueChange = { cacheTtl = it }, label = { Text("Cache TTL (menit)") }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = enabled, onCheckedChange = { enabled = it })
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aktifkan Provider API Eksternal", color = TextPrimary)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onSaveAndTest(providerName, baseUrl, rawApiKey, enabled, cacheTtl.toIntOrNull() ?: 30, true) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
            ) {
                Text("Simpan & Uji Koneksi")
            }
            OutlinedButton(
                onClick = { onSyncCatalog(baseUrl, rawApiKey) },
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, ImperialGold)
            ) {
                Text("Sinkronisasi Katalog", color = ChampagneGold)
            }
        }
    }
}

@Composable
private fun AdminSettingsAndLogsView(
    settings: GlobalSettings,
    auditLogs: List<AuditLog>,
    onSaveGlobal: (String, Boolean, String) -> Unit,
    onRotatePasscode: (String) -> Unit
) {
    var announcement by remember(settings) { mutableStateOf(settings.announcement) }
    var whatsapp by remember(settings) { mutableStateOf(settings.whatsappNumber) }
    var maintenance by remember(settings) { mutableStateOf(settings.maintenanceMode) }
    var newPasscode by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("dd MMM HH:mm", Locale("in", "ID")) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Pengaturan Global Aplikasi", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Pengumuman Beranda") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("Nomor WhatsApp Admin") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                Spacer(modifier = Modifier.width(8.dp))
                Text("Aktifkan Mode Pemeliharaan", color = TextPrimary)
            }
            Button(
                onClick = { onSaveGlobal(announcement, maintenance, whatsapp) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
            ) { Text("Simpan Pengaturan Aplikasi") }
        }

        item {
            HorizontalDivider(color = SurfaceCardBorder)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Rotasi Kode Akses Admin", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newPasscode,
                    onValueChange = { newPasscode = it },
                    label = { Text("Kode Baru (min. 6)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onRotatePasscode(newPasscode)
                        newPasscode = ""
                    },
                    enabled = newPasscode.length >= 6
                ) { Text("Perbarui") }
            }
        }

        item {
            HorizontalDivider(color = SurfaceCardBorder)
            Text("Audit Log Admin (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        items(auditLogs.take(30), key = { it.id }) { log ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, SurfaceCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                        log.createdAt?.let {
                            Text(dateFormat.format(it.toDate()), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                    Text(log.details, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Oleh: ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}
