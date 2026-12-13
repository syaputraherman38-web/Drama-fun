package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.NotificationItem
import com.example.data.model.UserProfile
import com.example.data.repository.FunDramaRepository
import com.example.data.repository.UserAppPreferences
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VipGoldBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    preferences: UserAppPreferences,
    favoritesCount: Int,
    historyCount: Int,
    unreadNotifCount: Int,
    onUpgradeVip: () -> Unit,
    onOpenWatchHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenHelp: () -> Unit,
    onUpdateName: (String) -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onToggleNotifyDramas: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale("in", "ID")) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifyDramas(granted)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Profil Pengguna", style = MaterialTheme.typography.displaySmall, color = TextPrimary)

        // User Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, SurfaceCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!userProfile?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = userProfile?.photoUrl,
                            contentDescription = "Avatar Pengguna",
                            modifier = Modifier.size(64.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = CrimsonSoft,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(32.dp))
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = userProfile?.displayName?.ifBlank { "Pengguna FUN DRAMA" } ?: "Memuat...",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            IconButton(onClick = { showEditNameDialog = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Edit, contentDescription = "Ubah Nama", tint = ImperialGold, modifier = Modifier.size(16.dp))
                            }
                        }
                        val contactLabel = userProfile?.phoneNumber?.takeIf { it.isNotBlank() }
                            ?: userProfile?.email.orEmpty()
                        Text(contactLabel, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        if (!userProfile?.phoneNumber.isNullOrBlank() &&
                            !userProfile?.email.isNullOrBlank() &&
                            userProfile?.email?.endsWith("@phone.fundrama.id") == false
                        ) {
                            Text(userProfile.email, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VipGoldBadge(if (userProfile?.vipActive == true) userProfile.tierEnum.labelId else "GRATIS")
                            userProfile?.vipExpiresAt?.takeIf { userProfile.vipActive }?.let { exp ->
                                Text("s/d ${dateFormat.format(exp.toDate())}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                            }
                        }
                    }
                }

                Button(
                    onClick = onUpgradeVip,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_upgrade_vip_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialGold, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (userProfile?.vipActive == true) "Perpanjang / Kelola VIP" else "Upgrade ke VIP", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Menu Shortcuts
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, SurfaceCardBorder)
        ) {
            Column {
                ProfileMenuRow(Icons.Filled.History, "Riwayat Menonton", "$historyCount drama", onOpenWatchHistory)
                HorizontalDivider(color = SurfaceCardBorder)
                ProfileMenuRow(Icons.Filled.Favorite, "Daftar Favorit", "$favoritesCount drama", onOpenFavorites)
                HorizontalDivider(color = SurfaceCardBorder)
                ProfileMenuRow(Icons.Filled.ReceiptLong, "Riwayat Pembayaran & VIP", "Lihat transaksi", onUpgradeVip)
                HorizontalDivider(color = SurfaceCardBorder)
                ProfileMenuRow(Icons.Filled.Notifications, "Notifikasi", if (unreadNotifCount > 0) "$unreadNotifCount baru" else "Semua terbaca", onOpenNotifications)
            }
        }

        // Preferences
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, SurfaceCardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pengaturan Pemutaran & Notifikasi", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Putar Otomatis Episode Berikutnya", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Switch(checked = preferences.autoNextEpisode, onCheckedChange = onToggleAutoNext)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notifikasi Drama & VIP", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Switch(
                        checked = preferences.notifyNewDramas,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleNotifyDramas(enabled)
                            }
                        }
                    )
                }
            }
        }

        // Support & Legal
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, SurfaceCardBorder)
        ) {
            Column {
                ProfileMenuRow(Icons.AutoMirrored.Filled.HelpOutline, "Pusat Bantuan", "FAQ & WhatsApp Admin", onOpenHelp)
                HorizontalDivider(color = SurfaceCardBorder)
                ProfileMenuRow(Icons.Filled.PrivacyTip, "Kebijakan Privasi", "", { showPrivacyDialog = true })
                HorizontalDivider(color = SurfaceCardBorder)
                ProfileMenuRow(Icons.Filled.Description, "Syarat dan Ketentuan", "", { showTermsDialog = true })
            }
        }

        OutlinedButton(
            onClick = { showLogoutConfirm = true },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CoralError.copy(alpha = 0.6f))
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CoralError)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Keluar Akun", color = CoralError, fontWeight = FontWeight.Bold)
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember { mutableStateOf(userProfile?.displayName ?: "") }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = SurfaceObsidian,
            title = { Text("Ubah Nama Pengguna", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Tampilan") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateName(nameInput)
                    showEditNameDialog = false
                }) { Text("Simpan", color = ChampagneGold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Batal", color = TextSecondary) }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = SurfaceObsidian,
            title = { Text("Kebijakan Privasi FUN DRAMA", color = TextPrimary) },
            text = {
                Text(
                    "Data akun, daftar favorit, riwayat menonton, dan transaksi VIP disimpan secara aman di database terisolasi per pengguna. FUN DRAMA tidak membagikan data pribadi Anda kepada pihak ketiga.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Tutup", color = ChampagneGold) }
            }
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            containerColor = SurfaceObsidian,
            title = { Text("Syarat & Ketentuan", color = TextPrimary) },
            text = {
                Text(
                    "Langganan VIP berlaku selama masa aktif paket (7/30/365 hari) setelah pembayaran diverifikasi oleh Admin resmi melalui WhatsApp 081265159767. Konten video resmi tunduk pada hak distribusi penyedia.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) { Text("Setuju", color = ChampagneGold) }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = SurfaceObsidian,
            title = { Text("Keluar dari FUN DRAMA?", color = TextPrimary) },
            text = { Text("Anda harus masuk kembali dengan Google untuk mengakses favorit dan status VIP.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    onLogout()
                }) { Text("Keluar", color = CoralError) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Batal", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    trailing: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
        if (trailing.isNotBlank()) {
            Text(trailing, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    onBack: () -> Unit,
    onMarkRead: (NotificationItem) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("in", "ID")) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
            }
            Text("Notifikasi", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        if (notifications.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.NotificationsNone,
                title = "Belum Ada Notifikasi",
                subtitle = "Pembaruan episode baru, status pembayaran VIP, dan pengumuman Admin akan tampil di sini."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMarkRead(notif) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (notif.readFlag) SurfaceObsidian else SurfaceElevated,
                        border = BorderStroke(1.dp, if (notif.readFlag) SurfaceCardBorder else ImperialGold.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (!notif.readFlag) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CrimsonRed))
                                }
                            }
                            Text(notif.body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            notif.createdAt?.let {
                                Text(dateFormat.format(it.toDate()), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
            }
            Text("Pusat Bantuan FUN DRAMA", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        FaqCard(
            q = "Bagaimana cara mengaktifkan paket VIP?",
            a = "Pilih paket Mingguan (Rp50.000), Bulanan (Rp250.000), atau Tahunan (Rp750.000), lalu hubungi Admin via WhatsApp 081265159767 dan unggah bukti pembayaran. VIP aktif setelah diverifikasi Admin."
        )
        FaqCard(
            q = "Mengapa beberapa episode menampilkan 'Sumber video belum tersedia'?",
            a = "Episode tersebut belum memiliki tautan streaming resmi aktif dari penyedia API drama China yang terhubung oleh Admin."
        )
        FaqCard(
            q = "Apakah riwayat menonton tersinkronisasi?",
            a = "Ya! Semua daftar favorit, riwayat episode, dan posisi detik terakhir disimpan di akun Google Anda."
        )

        Button(
            onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FunDramaRepository.WHATSAPP_WA_ME)))
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = ObsidianBlack)
        ) {
            Icon(Icons.Filled.Chat, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Hubungi Dukungan WhatsApp (${FunDramaRepository.WHATSAPP_ADMIN_NUMBER})", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FaqCard(q: String, a: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, SurfaceCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(q, style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            Text(a, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
