package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

enum class VipTier(val labelId: String) {
    FREE("Gratis"),
    WEEKLY("VIP Mingguan"),
    MONTHLY("VIP Bulanan"),
    YEARLY("VIP Tahunan");

    companion object {
        fun fromRaw(raw: String?): VipTier = entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class AccountStatus(val labelId: String) {
    ACTIVE("Aktif"),
    BLOCKED("Diblokir");

    companion object {
        fun fromRaw(raw: String?): AccountStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class TransactionStatus(val labelId: String) {
    MENUNGGU_PEMBAYARAN("Menunggu Pembayaran"),
    MENUNGGU_VERIFIKASI("Menunggu Verifikasi"),
    BERHASIL("Berhasil"),
    DITOLAK("Ditolak"),
    KEDALUWARSA("Kedaluwarsa");

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: MENUNGGU_PEMBAYARAN
    }
}

enum class VipPlan(
    val planId: String,
    val title: String,
    val priceIdr: Long,
    val durationDays: Int,
    val badge: String,
    val highlights: List<String>
) {
    WEEKLY(
        planId = "WEEKLY",
        title = "Paket Mingguan",
        priceIdr = 50_000L,
        durationDays = 7,
        badge = "HEMAT COBA",
        highlights = listOf(
            "Akses semua drama VIP selama 7 hari",
            "Streaming adaptif hingga 1080P Full HD",
            "Tanpa iklan internal & prioritas rilis baru"
        )
    ),
    MONTHLY(
        planId = "MONTHLY",
        title = "Paket Bulanan",
        priceIdr = 250_000L,
        durationDays = 30,
        badge = "PALING POPULER",
        highlights = listOf(
            "Akses penuh seluruh katalog VIP 30 hari",
            "Resolusi hingga 1080P + Subtitle Indonesia & EN",
            "Sinkronisasi riwayat & favorit lintas perangkat"
        )
    ),
    YEARLY(
        planId = "YEARLY",
        title = "Paket Tahunan",
        priceIdr = 750_000L,
        durationDays = 365,
        badge = "SUPER HEMAT",
        highlights = listOf(
            "Nikmati akses VIP penuh 365 hari non-stop",
            "Hemat besar dibanding langganan bulanan",
            "Prioritas drama eksklusif & unduhan berlisensi"
        )
    );

    companion object {
        fun fromId(id: String?): VipPlan = entries.firstOrNull { it.planId == id } ?: MONTHLY
    }
}

fun formatIdr(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale("in", "ID"))
    return "Rp${formatter.format(amount)}"
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String? = null,
    val photoUrl: String? = null,
    val vipTier: String = VipTier.FREE.name,
    val vipExpiresAt: Timestamp? = null,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val vipActive: Boolean
        get() = AccountStatus.fromRaw(accountStatus) == AccountStatus.ACTIVE &&
            VipTier.fromRaw(vipTier) != VipTier.FREE &&
            vipExpiresAt != null &&
            vipExpiresAt.toDate().after(Date())

    val tierEnum: VipTier
        get() = if (vipActive) VipTier.fromRaw(vipTier) else VipTier.FREE
}

@Keep
@IgnoreExtraProperties
data class Drama(
    @DocumentId val id: String = "",
    val titleId: String = "",
    val originalTitle: String = "",
    val posterKey: String = "img_poster_ceo",
    val thumbnailKey: String = "img_poster_ceo",
    val bannerKey: String = "img_hero_imperial",
    val description: String = "",
    val genres: List<String> = emptyList(),
    val categoryPrimary: String = "Romantis",
    val country: String = "China",
    val releaseYear: Int = 2026,
    val cast: List<String> = emptyList(),
    val director: String = "",
    val totalEpisodes: Int = 1,
    val episodeDurationMinutes: Int = 45,
    val rating: Double = 0.0,
    val viewCount: Long = 0L,
    val favoriteCount: Long = 0L,
    val airingStatus: String = "COMPLETED",
    val availableSubtitles: List<String> = listOf("Indonesia", "English"),
    val availableQualities: List<String> = listOf("360P", "480P", "540P", "720P", "1080P"),
    val vipRequired: Boolean = false,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val demoContent: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Episode(
    @DocumentId val id: String = "",
    val dramaId: String = "",
    val episodeNumber: Int = 1,
    val title: String = "",
    val thumbnailKey: String = "img_hero_imperial",
    val durationSeconds: Int = 1800,
    val vipOnly: Boolean = false,
    val freePreview: Boolean = true,
    val downloadAllowed: Boolean = false,
    val hasVideoSource: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EpisodeStream(
    @DocumentId val id: String = "",
    val episodeId: String = "",
    val hlsUrl: String? = null,
    val dashUrl: String? = null,
    val mp4Url: String? = null,
    val subtitleIdUrl: String? = null,
    val subtitleEnUrl: String? = null,
    val qualities: List<String> = listOf("360P", "480P", "540P", "720P", "1080P"),
    val providerName: String = "demo",
    val updatedAt: Timestamp? = null
) {
    val primaryStreamUrl: String?
        get() = hlsUrl?.takeIf { it.isNotBlank() }
            ?: dashUrl?.takeIf { it.isNotBlank() }
            ?: mp4Url?.takeIf { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val dramaId: String = "",
    val dramaTitle: String = "",
    val posterKey: String = "img_poster_ceo",
    val categoryPrimary: String = "Romantis",
    val rating: Double = 0.0,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryItem(
    @DocumentId val id: String = "",
    val dramaId: String = "",
    val dramaTitle: String = "",
    val posterKey: String = "img_poster_ceo",
    val episodeId: String = "",
    val episodeNumber: Int = 1,
    val episodeTitle: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Keep
@IgnoreExtraProperties
data class VipTransaction(
    @DocumentId val id: String = "",
    val transactionCode: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val planId: String = VipPlan.MONTHLY.planId,
    val planName: String = VipPlan.MONTHLY.title,
    val amountIdr: Long = VipPlan.MONTHLY.priceIdr,
    val durationDays: Int = VipPlan.MONTHLY.durationDays,
    val status: String = TransactionStatus.MENUNGGU_PEMBAYARAN.name,
    val whatsappSent: Boolean = false,
    val proofNote: String? = null,
    val proofPreviewBase64: String? = null,
    val verifiedBy: String? = null,
    val verifiedAt: Timestamp? = null,
    val rejectionReason: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: TransactionStatus
        get() = TransactionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "ANNOUNCEMENT",
    val targetDramaId: String? = null,
    val readFlag: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GlobalSettings(
    @DocumentId val id: String = "",
    val settingKey: String = "global",
    val appTitle: String = "FUN DRAMA",
    val announcement: String = "Selamat datang di FUN DRAMA! Nikmati drama China pilihan dengan kualitas HD.",
    val maintenanceMode: Boolean = false,
    val whatsappNumber: String = "081265159767",
    val weeklyPriceIdr: Long = 50_000L,
    val monthlyPriceIdr: Long = 250_000L,
    val yearlyPriceIdr: Long = 750_000L,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ApiProviderSettings(
    @DocumentId val id: String = "",
    val settingKey: String = "api_provider",
    val providerName: String = "Demo Catalog Provider",
    val baseUrl: String = "",
    val hasApiKeyConfigured: Boolean = false,
    val keyMasked: String = "",
    val enabled: Boolean = false,
    val cacheTtlMinutes: Int = 30,
    val lastSyncStatus: String = "Mode Katalog Demo Aktif",
    val lastErrorLog: String = "",
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSecuritySettings(
    @DocumentId val id: String = "",
    val settingKey: String = "admin_security",
    val passcodeHash: String = "",
    val failedAttempts: Int = 0,
    val lockedUntilEpochMs: Long = 0L,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
