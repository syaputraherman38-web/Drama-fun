package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.data.repository.FunDramaRepository
import com.example.ui.components.VipGoldBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun VipPackagesScreen(
    userProfile: UserProfile?,
    transactions: List<VipTransaction>,
    onBack: () -> Unit,
    onCreateTransaction: suspend (VipPlan) -> Result<VipTransaction>,
    onOpenTransaction: (VipTransaction) -> Unit
) {
    val scope = rememberCoroutineScope()
    var creatingPlanId by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("in", "ID")) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                }
                Text("Paket VIP FUN DRAMA", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        // Current VIP Status Banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceObsidian,
                border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(Brush.horizontalGradient(listOf(Color(0xFF281D0A), SurfaceObsidian)))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Status Langganan Anda", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                            VipGoldBadge(if (userProfile?.vipActive == true) userProfile.tierEnum.labelId else "GRATIS")
                        }
                        if (userProfile?.vipActive == true && userProfile.vipExpiresAt != null) {
                            Text(
                                text = "Aktif hingga ${dateFormat.format(userProfile.vipExpiresAt.toDate())}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldSuccess
                            )
                        } else {
                            Text(
                                text = "Upgrade ke VIP untuk membuka semua episode eksklusif hingga 1080P. Pembayaran diverifikasi manual melalui WhatsApp resmi Admin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (errorMsg != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CoralError.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CoralError)
                ) {
                    Text(errorMsg ?: "", modifier = Modifier.padding(12.dp), color = TextPrimary)
                }
            }
        }

        // Three VIP Plans
        items(VipPlan.entries) { plan ->
            val isPopular = plan == VipPlan.MONTHLY
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isPopular) Color(0xFF1B1512) else SurfaceObsidian,
                border = BorderStroke(if (isPopular) 1.5.dp else 1.dp, if (isPopular) ImperialGold else SurfaceCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vip_plan_${plan.planId}")
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(plan.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text("Masa aktif ${plan.durationDays} hari", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isPopular) ImperialGold else GoldSoft
                        ) {
                            Text(
                                text = plan.badge,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isPopular) ObsidianBlack else ChampagneGold
                            )
                        }
                    }

                    Text(
                        text = formatIdr(plan.priceIdr),
                        style = MaterialTheme.typography.displaySmall,
                        color = ChampagneGold
                    )

                    plan.highlights.forEach { hl ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                            Text(hl, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }

                    Button(
                        onClick = {
                            creatingPlanId = plan.planId
                            errorMsg = null
                            scope.launch {
                                val res = onCreateTransaction(plan)
                                creatingPlanId = null
                                res.fold(
                                    onSuccess = { tx -> onOpenTransaction(tx) },
                                    onFailure = { err -> errorMsg = err.localizedMessage ?: "Gagal membuat transaksi" }
                                )
                            }
                        },
                        enabled = creatingPlanId == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("select_plan_button_${plan.planId}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPopular) ImperialGold else CrimsonRed,
                            contentColor = if (isPopular) ObsidianBlack else TextPrimary
                        )
                    ) {
                        if (creatingPlanId == plan.planId) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Pilih ${plan.title}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Transaction History
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Riwayat Transaksi Anda", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }

        if (transactions.isEmpty()) {
            item {
                Text("Belum ada transaksi langganan.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                TransactionSummaryCard(tx = tx, dateFormat = dateFormat, onClick = { onOpenTransaction(tx) })
            }
        }
    }
}

@Composable
fun TransactionSummaryCard(
    tx: VipTransaction,
    dateFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    val statusColor = when (tx.statusEnum) {
        TransactionStatus.BERHASIL -> EmeraldSuccess
        TransactionStatus.DITOLAK, TransactionStatus.KEDALUWARSA -> CoralError
        TransactionStatus.MENUNGGU_VERIFIKASI -> ChampagneGold
        TransactionStatus.MENUNGGU_PEMBAYARAN -> AmberWarning
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, SurfaceCardBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.transactionCode, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                Text("${tx.planName} • ${formatIdr(tx.amountIdr)}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                tx.createdAt?.let {
                    Text(dateFormat.format(it.toDate()), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = tx.statusEnum.labelId,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
            }
        }
    }
}

@Composable
fun PaymentDetailScreen(
    transaction: VipTransaction,
    whatsappNumber: String,
    onBack: () -> Unit,
    onSubmitConfirmation: (txId: String, whatsappSent: Boolean, proofNote: String, proofBase64: String?) -> Unit
) {
    val context = LocalContext.current
    var proofNote by remember(transaction.id) { mutableStateOf(transaction.proofNote ?: "") }
    var whatsappOpened by remember(transaction.id) { mutableStateOf(transaction.whatsappSent) }
    var proofBase64 by remember(transaction.id) { mutableStateOf(transaction.proofPreviewBase64) }
    var proofBitmap by remember(transaction.id) {
        mutableStateOf<Bitmap?>(
            transaction.proofPreviewBase64?.let { b64 ->
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            }
        )
    }

    // Zero-permission Android Photo Picker per Google Play Policy
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream)
                    if (raw != null) {
                        val maxDim = 640
                        val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
                        val scaled = Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                        proofBitmap = scaled
                        proofBase64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
            }
            Text("Pembayaran via WhatsApp", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        // Invoice Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ID Transaksi", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(transaction.transactionCode, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Paket", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${transaction.planName} (${transaction.durationDays} Hari)", color = TextPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Pembayaran", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(formatIdr(transaction.amountIdr), style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("WhatsApp Admin Resmi", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(whatsappNumber.ifBlank { FunDramaRepository.WHATSAPP_ADMIN_NUMBER }, color = WhatsAppGreen, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = SurfaceCardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Status", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = transaction.statusEnum.labelId,
                        style = MaterialTheme.typography.labelLarge,
                        color = when (transaction.statusEnum) {
                            TransactionStatus.BERHASIL -> EmeraldSuccess
                            TransactionStatus.DITOLAK -> CoralError
                            else -> ChampagneGold
                        }
                    )
                }
                if (!transaction.rejectionReason.isNullOrBlank()) {
                    Text("Alasan penolakan: ${transaction.rejectionReason}", color = CoralError, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Step-by-step instructions
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, SurfaceCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Langkah Aktivasi VIP:", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("1. Tekan tombol 'HUBUNGI ADMIN VIA WHATSAPP' untuk mengirim detail transaksi otomatis.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("2. Lakukan transfer sesuai nominal & kirim bukti pembayaran ke Admin WhatsApp (${FunDramaRepository.WHATSAPP_ADMIN_NUMBER}).", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("3. Unggah bukti transfer di bawah ini (opsional) lalu tekan kirim konfirmasi.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("4. VIP aktif otomatis segera setelah Admin memverifikasi transaksi Anda.", style = MaterialTheme.typography.bodyMedium, color = ChampagneGold)
            }
        }

        // WhatsApp CTA
        Button(
            onClick = {
                val message = """
                    Halo Admin FUN DRAMA.

                    Saya ingin melakukan pembayaran langganan.

                    ID Transaksi: ${transaction.transactionCode}
                    Nama: ${transaction.userName}
                    Paket: ${transaction.planName}
                    Harga: ${formatIdr(transaction.amountIdr)}

                    Mohon konfirmasi pembayaran saya.
                """.trimIndent()
                val encoded = URLEncoder.encode(message, "UTF-8")
                val waUrl = "${FunDramaRepository.WHATSAPP_WA_ME}?text=$encoded"
                whatsappOpened = true
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("contact_whatsapp_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = ObsidianBlack)
        ) {
            Icon(Icons.Filled.Chat, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("HUBUNGI ADMIN VIA WHATSAPP", fontWeight = FontWeight.Bold)
        }

        if (transaction.statusEnum == TransactionStatus.MENUNGGU_PEMBAYARAN) {
            OutlinedTextField(
                value = proofNote,
                onValueChange = { proofNote = it },
                label = { Text("Catatan Transfer (Bank/E-Wallet & Atas Nama)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ImperialGold,
                    unfocusedBorderColor = SurfaceCardBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SurfaceCardBorder)
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = ChampagneGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (proofBitmap != null) "Ganti Bukti Pembayaran" else "Unggah Bukti Pembayaran (Galeri)", color = TextPrimary)
            }

            proofBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Preview Bukti Pembayaran",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Button(
                onClick = {
                    onSubmitConfirmation(
                        transaction.id,
                        whatsappOpened,
                        proofNote.ifBlank { "Bukti telah dikirim via WhatsApp" },
                        proofBase64
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_payment_proof_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
            ) {
                Text("Kirim Konfirmasi Pembayaran", fontWeight = FontWeight.Bold)
            }
        }
    }
}
