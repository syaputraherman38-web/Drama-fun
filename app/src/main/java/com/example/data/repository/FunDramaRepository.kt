package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.data.model.*
import com.example.data.remote.DramaProviderAdapter
import com.example.data.remote.RetrofitDramaProviderAdapter
import com.example.data.seed.DemoCatalogSeeder
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class FunDramaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val providerAdapter: DramaProviderAdapter = RetrofitDramaProviderAdapter()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val OWNER_BOOTSTRAP_EMAIL = "syaputraherman38@gmail.com"
        const val WHATSAPP_ADMIN_NUMBER = "081265159767"
        const val WHATSAPP_WA_ME = "https://wa.me/6281265159767"

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna wajib masuk dengan Google sebelum mengakses Firestore.")
    }

    // --- USER PROFILE & RBAC ---

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?,
        phoneNumber: String? = null
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "ID pengguna tidak cocok." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val cleanPhone = phoneNumber?.trim()?.takeIf { it.isNotBlank() }?.take(32)
                val safeName = displayName.ifBlank {
                    cleanPhone ?: email.substringBefore("@").ifBlank { "Penonton FUN DRAMA" }
                }.take(80)
                val fallbackEmail = email.ifBlank {
                    if (cleanPhone != null) "${cleanPhone.filter { it.isDigit() }}@phone.fundrama.id"
                    else "user@fundrama.id"
                }.take(160)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to fallbackEmail,
                    "vipTier" to VipTier.FREE.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone != null) {
                    payload["phoneNumber"] = cleanPhone
                }
                if (!photoUrl.isNullOrBlank()) {
                    payload["photoUrl"] = photoUrl.take(600)
                }
                ref.set(payload).await()
                // Welcome notification
                val notifId = "welcome_${uid.take(12)}"
                db.collection("users").document(uid).collection("notifications").document(notifId)
                    .set(
                        mapOf(
                            "title" to "Selamat Datang di FUN DRAMA",
                            "body" to "Jelajahi ratusan episode drama China pilihan. Upgrade VIP kapan saja untuk akses penuh 1080P!",
                            "type" to "ANNOUNCEMENT",
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } else if (!phoneNumber.isNullOrBlank() && snap.getString("phoneNumber").isNullOrBlank()) {
                ref.update(
                    mapOf(
                        "phoneNumber" to phoneNumber.trim().take(32),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserProfileName(uid: String, newName: String): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val clean = newName.trim().take(80)
            require(clean.isNotBlank()) { "Nama tampilan tidak boleh kosong." }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(uid: String, email: String?): Boolean {
        if (!email.isNullOrBlank() && email.equals(OWNER_BOOTSTRAP_EMAIL, ignoreCase = true) && auth.currentUser?.isEmailVerified == true) {
            return true
        }
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    // --- DRAMAS & EPISODES ---

    fun observeDramas(): Flow<List<Drama>> = flow {
        requireUserId()
        val path = "dramas"
        emitAll(
            db.collection("dramas")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Drama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeEpisodes(dramaId: String): Flow<List<Episode>> = flow {
        requireUserId()
        val path = "dramas/$dramaId/episodes"
        emitAll(
            db.collection("dramas").document(dramaId).collection("episodes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.episodeNumber }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun getEpisodeStream(dramaId: String, episodeId: String): Result<EpisodeStream?> {
        val docPath = "dramas/$dramaId/episodes/$episodeId/streams/primary"
        return try {
            requireUserId()
            val snap = db.collection("dramas").document(dramaId)
                .collection("episodes").document(episodeId)
                .collection("streams").document("primary")
                .get().await()
            val stream = if (snap.exists()) {
                snap.toObject(EpisodeStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(stream)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementDramaViewCount(dramaId: String): Result<Unit> {
        val docPath = "dramas/$dramaId"
        return try {
            requireUserId()
            db.collection("dramas").document(dramaId).update(
                mapOf(
                    "viewCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- FAVORITES & WATCH HISTORY ---

    fun observeFavorites(uid: String): Flow<List<FavoriteItem>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FavoriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleFavorite(uid: String, drama: Drama, currentlyFavorite: Boolean): Result<Boolean> {
        val docPath = "users/$uid/favorites/${drama.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val favRef = db.collection("users").document(uid).collection("favorites").document(drama.id)
            if (currentlyFavorite) {
                favRef.delete().await()
                Result.success(false)
            } else {
                favRef.set(
                    mapOf(
                        "dramaId" to drama.id,
                        "dramaTitle" to drama.titleId.take(160),
                        "posterKey" to drama.posterKey.take(500),
                        "categoryPrimary" to drama.categoryPrimary.take(60),
                        "rating" to drama.rating,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeWatchHistory(uid: String): Flow<List<WatchHistoryItem>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/watch_history"
        emitAll(
            db.collection("users").document(uid).collection("watch_history")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchHistoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveWatchProgress(
        uid: String,
        drama: Drama,
        episode: Episode,
        positionMs: Long,
        durationMs: Long
    ): Result<Unit> {
        val docPath = "users/$uid/watch_history/${drama.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val ref = db.collection("users").document(uid).collection("watch_history").document(drama.id)
            val snap = ref.get().await()
            val safePos = positionMs.coerceAtLeast(0L)
            val safeDur = durationMs.coerceAtLeast(0L)
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "episodeId" to episode.id,
                        "episodeNumber" to episode.episodeNumber,
                        "episodeTitle" to episode.title.take(160),
                        "positionMs" to safePos,
                        "durationMs" to safeDur,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "dramaId" to drama.id,
                        "dramaTitle" to drama.titleId.take(160),
                        "posterKey" to drama.posterKey.take(500),
                        "episodeId" to episode.id,
                        "episodeNumber" to episode.episodeNumber,
                        "episodeTitle" to episode.title.take(160),
                        "positionMs" to safePos,
                        "durationMs" to safeDur,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchHistoryItem(uid: String, dramaId: String): Result<Unit> {
        val docPath = "users/$uid/watch_history/$dramaId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("watch_history").document(dramaId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> {
        val docPath = "users/$uid/notifications/$notifId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update("readFlag", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- VIP TRANSACTIONS & WHATSAPP PAYMENT ---

    fun observeUserTransactions(uid: String): Flow<List<VipTransaction>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "transactions"
        emitAll(
            db.collection("transactions")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VipTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createVipTransaction(
        user: UserProfile,
        plan: VipPlan
    ): Result<VipTransaction> {
        val txId = "tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val docPath = "transactions/$txId"
        return try {
            val uid = requireUserId()
            check(uid == user.userId)
            val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            val code = "FD-$datePart-${UUID.randomUUID().toString().take(4).uppercase(Locale.US)}"
            val payload = mapOf(
                "transactionCode" to code,
                "userId" to uid,
                "userName" to user.displayName.ifBlank { "Pengguna FUN DRAMA" }.take(80),
                "userEmail" to user.email.ifBlank { "user@fundrama.id" }.take(160),
                "planId" to plan.planId,
                "planName" to plan.title,
                "amountIdr" to plan.priceIdr,
                "durationDays" to plan.durationDays,
                "status" to TransactionStatus.MENUNGGU_PEMBAYARAN.name,
                "whatsappSent" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("transactions").document(txId).set(payload).await()
            val createdSnap = db.collection("transactions").document(txId).get().await()
            val created = createdSnap.toObject(VipTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: VipTransaction(
                    id = txId,
                    transactionCode = code,
                    userId = uid,
                    userName = user.displayName,
                    userEmail = user.email,
                    planId = plan.planId,
                    planName = plan.title,
                    amountIdr = plan.priceIdr,
                    durationDays = plan.durationDays,
                    status = TransactionStatus.MENUNGGU_PEMBAYARAN.name
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitPaymentConfirmation(
        txId: String,
        whatsappSent: Boolean,
        proofNote: String,
        proofPreviewBase64: String?
    ): Result<Unit> {
        val docPath = "transactions/$txId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to TransactionStatus.MENUNGGU_VERIFIKASI.name,
                "whatsappSent" to whatsappSent,
                "proofNote" to proofNote.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!proofPreviewBase64.isNullOrBlank()) {
                updates["proofPreviewBase64"] = proofPreviewBase64.take(195_000)
            }
            db.collection("transactions").document(txId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- GLOBAL SETTINGS ---

    fun observeGlobalSettings(): Flow<GlobalSettings> = flow {
        requireUserId()
        val path = "app_settings/global"
        emitAll(
            db.collection("app_settings").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(GlobalSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: GlobalSettings()
                    } else GlobalSettings()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    // --- ADMIN OPERATIONS (RBAC PROTECTED) ---

    suspend fun verifyOrSetAdminPasscode(inputCode: String): Result<Boolean> {
        val path = "app_settings/admin_security"
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email ?: ""
            val isAdmin = checkIsAdmin(uid, email)
            if (!isAdmin) {
                return Result.failure(SecurityException("Akses ditolak: akun bukan administrator."))
            }
            val clean = inputCode.trim()
            require(clean.length >= 6) { "Kode akses minimal 6 karakter." }
            val inputHash = sha256Hex(clean)

            val docRef = db.collection("app_settings").document("admin_security")
            val snap = docRef.get().await()
            val nowMs = System.currentTimeMillis()
            val existingSec = if (snap.exists()) {
                snap.toObject(AdminSecuritySettings::class.java) ?: AdminSecuritySettings()
            } else AdminSecuritySettings()

            if (existingSec.lockedUntilEpochMs > nowMs) {
                val waitSec = ((existingSec.lockedUntilEpochMs - nowMs) / 1000L).coerceAtLeast(1L)
                return Result.failure(IllegalStateException("Terlalu banyak percobaan gagal. Coba lagi dalam $waitSec detik."))
            }

            // Check against stored hash in Firestore OR BuildConfig.ADMIN_ACCESS_HASH (configured via Secrets panel)
            val envHash = BuildConfig.ADMIN_ACCESS_HASH.trim().takeUnless { it.equals("UNSET", ignoreCase = true) } ?: ""
            val activeHash = existingSec.passcodeHash.ifBlank { envHash }

            if (activeHash.isBlank()) {
                // First-time setup by verified bootstrapped owner: register hashed passcode securely in Firestore
                docRef.set(
                    mapOf(
                        "settingKey" to "admin_security",
                        "passcodeHash" to inputHash,
                        "failedAttempts" to 0,
                        "lockedUntilEpochMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog("ADMIN_PASSCODE_INIT", "app_settings", "admin_security", "Inisialisasi hash kode akses admin")
                return Result.success(true)
            }

            if (inputHash.equals(activeHash, ignoreCase = true)) {
                if (snap.exists() && existingSec.failedAttempts > 0) {
                    docRef.update(
                        mapOf(
                            "failedAttempts" to 0,
                            "lockedUntilEpochMs" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                writeAuditLog("ADMIN_LOGIN_SUCCESS", "admin_session", uid, "Login panel admin berhasil")
                Result.success(true)
            } else {
                val nextAttempts = existingSec.failedAttempts + 1
                val lockUntil = if (nextAttempts >= 5) nowMs + 300_000L else 0L
                docRef.set(
                    mapOf(
                        "settingKey" to "admin_security",
                        "passcodeHash" to activeHash,
                        "failedAttempts" to nextAttempts,
                        "lockedUntilEpochMs" to lockUntil,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog("ADMIN_LOGIN_FAILED", "admin_session", uid, "Percobaan gagal ke-$nextAttempts")
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rotateAdminPasscode(newCode: String): Result<Unit> {
        val path = "app_settings/admin_security"
        return try {
            requireUserId()
            val clean = newCode.trim()
            require(clean.length >= 6) { "Kode akses baru minimal 6 karakter." }
            db.collection("app_settings").document("admin_security").set(
                mapOf(
                    "settingKey" to "admin_security",
                    "passcodeHash" to sha256Hex(clean),
                    "failedAttempts" to 0,
                    "lockedUntilEpochMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("ADMIN_PASSCODE_ROTATED", "app_settings", "admin_security", "Kode akses admin diperbarui")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        requireUserId()
        val path = "users"
        emitAll(
            db.collection("users").snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllTransactionsAdmin(): Flow<List<VipTransaction>> = flow {
        requireUserId()
        val path = "transactions"
        emitAll(
            db.collection("transactions").snapshots()
                .map { snap ->
                    snap.toObjects(VipTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeApiProviderSettings(): Flow<ApiProviderSettings> = flow {
        requireUserId()
        val path = "app_settings/api_provider"
        emitAll(
            db.collection("app_settings").document("api_provider").snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(ApiProviderSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: ApiProviderSettings()
                    } else ApiProviderSettings()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeAuditLogsAdmin(): Flow<List<AuditLog>> = flow {
        requireUserId()
        val path = "audit_logs"
        emitAll(
            db.collection("audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun approveTransactionAdmin(tx: VipTransaction): Result<Unit> {
        val path = "transactions/${tx.id}"
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin@fundrama.id"
            check(tx.statusEnum == TransactionStatus.MENUNGGU_PEMBAYARAN || tx.statusEnum == TransactionStatus.MENUNGGU_VERIFIKASI) {
                "Transaksi sudah berada pada status akhir (${tx.statusEnum.labelId}) dan tidak dapat disetujui dua kali."
            }

            val userRef = db.collection("users").document(tx.userId)
            val userSnap = userRef.get().await()
            val existingProfile = userSnap.toObject(UserProfile::class.java)
            val baseMillis = maxOf(
                System.currentTimeMillis(),
                existingProfile?.vipExpiresAt?.toDate()?.time ?: 0L
            )
            val newExpiryDate = Date(baseMillis + tx.durationDays * 86_400_000L)
            val newExpiryTs = Timestamp(newExpiryDate)

            val batch = db.batch()
            val txRef = db.collection("transactions").document(tx.id)
            batch.update(
                txRef,
                mapOf(
                    "status" to TransactionStatus.BERHASIL.name,
                    "verifiedBy" to adminEmail,
                    "verifiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "vipTier" to tx.planId,
                    "vipExpiresAt" to newExpiryTs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(tx.userId).collection("notifications").document("pay_${tx.id}")
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Pembayaran VIP Disetujui!",
                    "body" to "Transaksi ${tx.transactionCode} (${tx.planName}) berhasil diverifikasi. Akses VIP Anda aktif selama ${tx.durationDays} hari.",
                    "type" to "PAYMENT_SUCCESS",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val auditRef = db.collection("audit_logs").document("log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}")
            batch.set(
                auditRef,
                mapOf(
                    "actorUid" to adminUid,
                    "actorEmail" to adminEmail,
                    "action" to "APPROVE_PAYMENT",
                    "targetType" to "transaction",
                    "targetId" to tx.id,
                    "details" to "Menyetujui ${tx.transactionCode} (${tx.planName} ${formatIdr(tx.amountIdr)}) untuk ${tx.userEmail}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectTransactionAdmin(tx: VipTransaction, reason: String): Result<Unit> {
        val path = "transactions/${tx.id}"
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin@fundrama.id"
            check(tx.statusEnum == TransactionStatus.MENUNGGU_PEMBAYARAN || tx.statusEnum == TransactionStatus.MENUNGGU_VERIFIKASI) {
                "Transaksi sudah diproses sebelumnya."
            }
            val cleanReason = reason.trim().ifBlank { "Bukti pembayaran tidak valid atau belum diterima." }.take(300)
            val batch = db.batch()
            batch.update(
                db.collection("transactions").document(tx.id),
                mapOf(
                    "status" to TransactionStatus.DITOLAK.name,
                    "verifiedBy" to adminEmail,
                    "verifiedAt" to FieldValue.serverTimestamp(),
                    "rejectionReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(tx.userId).collection("notifications").document("rej_${tx.id}"),
                mapOf(
                    "title" to "Pembayaran Ditolak",
                    "body" to "Transaksi ${tx.transactionCode} ditolak: $cleanReason",
                    "type" to "PAYMENT_REJECTED",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document("log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"),
                mapOf(
                    "actorUid" to adminUid,
                    "actorEmail" to adminEmail,
                    "action" to "REJECT_PAYMENT",
                    "targetType" to "transaction",
                    "targetId" to tx.id,
                    "details" to "Menolak ${tx.transactionCode}: $cleanReason",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserVipManualAdmin(
        targetUser: UserProfile,
        tier: VipTier,
        durationDays: Int,
        accountStatus: AccountStatus
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            requireUserId()
            val expiry = if (tier == VipTier.FREE) {
                Timestamp(Date(System.currentTimeMillis() - 1000L))
            } else {
                Timestamp(Date(System.currentTimeMillis() + durationDays * 86_400_000L))
            }
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "vipTier" to tier.name,
                    "vipExpiresAt" to expiry,
                    "accountStatus" to accountStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                "ADMIN_USER_UPDATE",
                "user",
                targetUser.userId,
                "Set VIP=${tier.name} ($durationDays hari), status=${accountStatus.name} untuk ${targetUser.email}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDramaAdmin(drama: Drama, isNew: Boolean): Result<String> {
        val dramaId = if (isNew || drama.id.isBlank()) {
            "drama_${System.currentTimeMillis()}"
        } else drama.id
        val path = "dramas/$dramaId"
        return try {
            requireUserId()
            val ref = db.collection("dramas").document(dramaId)
            val payload = mutableMapOf<String, Any>(
                "titleId" to drama.titleId.trim().take(160),
                "originalTitle" to drama.originalTitle.ifBlank { drama.titleId }.trim().take(160),
                "posterKey" to drama.posterKey.ifBlank { "img_poster_ceo" }.take(500),
                "thumbnailKey" to drama.thumbnailKey.ifBlank { drama.posterKey }.take(500),
                "bannerKey" to drama.bannerKey.ifBlank { "img_hero_imperial" }.take(500),
                "description" to drama.description.ifBlank { "Drama China pilihan FUN DRAMA." }.take(3000),
                "genres" to drama.genres.ifEmpty { listOf(drama.categoryPrimary) }.take(8),
                "categoryPrimary" to drama.categoryPrimary.ifBlank { "Romantis" }.take(60),
                "country" to drama.country.ifBlank { "China" }.take(60),
                "releaseYear" to drama.releaseYear.coerceIn(1980, 2035),
                "cast" to drama.cast.take(20),
                "director" to drama.director.ifBlank { "Sutradara" }.take(120),
                "totalEpisodes" to drama.totalEpisodes.coerceIn(1, 500),
                "episodeDurationMinutes" to drama.episodeDurationMinutes.coerceIn(1, 240),
                "rating" to drama.rating.coerceIn(0.0, 10.0),
                "viewCount" to drama.viewCount.coerceAtLeast(0L),
                "favoriteCount" to drama.favoriteCount.coerceAtLeast(0L),
                "airingStatus" to if (drama.airingStatus == "ONGOING") "ONGOING" else "COMPLETED",
                "availableSubtitles" to drama.availableSubtitles.ifEmpty { listOf("Indonesia") }.take(10),
                "availableQualities" to drama.availableQualities.ifEmpty { listOf("720P") }.take(6),
                "vipRequired" to drama.vipRequired,
                "featured" to drama.featured,
                "trending" to drama.trending,
                "demoContent" to drama.demoContent,
                "sortOrder" to drama.sortOrder.coerceAtLeast(0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val existingSnap = ref.get().await()
                if (existingSnap.exists()) {
                    ref.update(payload).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    ref.set(payload).await()
                }
            }
            writeAuditLog(
                if (isNew) "CREATE_DRAMA" else "UPDATE_DRAMA",
                "drama",
                dramaId,
                "${drama.titleId} (VIP=${drama.vipRequired})"
            )
            Result.success(dramaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDramaAdmin(dramaId: String, title: String): Result<Unit> {
        val path = "dramas/$dramaId"
        return try {
            requireUserId()
            db.collection("dramas").document(dramaId).delete().await()
            writeAuditLog("DELETE_DRAMA", "drama", dramaId, "Menghapus drama: $title")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEpisodeAndStreamAdmin(
        dramaId: String,
        episode: Episode,
        hlsUrl: String?,
        mp4Url: String?,
        subtitleIdUrl: String?,
        subtitleEnUrl: String?
    ): Result<Unit> {
        val epId = episode.id.ifBlank { "ep_${episode.episodeNumber}" }
        val path = "dramas/$dramaId/episodes/$epId"
        return try {
            requireUserId()
            val hasSource = !hlsUrl.isNullOrBlank() || !mp4Url.isNullOrBlank()
            val epRef = db.collection("dramas").document(dramaId).collection("episodes").document(epId)
            val snap = epRef.get().await()
            val epPayload = mutableMapOf<String, Any>(
                "dramaId" to dramaId,
                "episodeNumber" to episode.episodeNumber.coerceIn(1, 500),
                "title" to episode.title.ifBlank { "Episode ${episode.episodeNumber}" }.take(160),
                "thumbnailKey" to episode.thumbnailKey.ifBlank { "img_hero_imperial" }.take(500),
                "durationSeconds" to episode.durationSeconds.coerceIn(1, 18000),
                "vipOnly" to episode.vipOnly,
                "freePreview" to !episode.vipOnly,
                "downloadAllowed" to episode.downloadAllowed,
                "hasVideoSource" to hasSource,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                epPayload["createdAt"] = FieldValue.serverTimestamp()
                epRef.set(epPayload).await()
            } else {
                epRef.update(epPayload).await()
            }

            val streamRef = epRef.collection("streams").document("primary")
            if (hasSource) {
                val streamPayload = mutableMapOf<String, Any>(
                    "episodeId" to epId,
                    "qualities" to listOf("360P", "480P", "540P", "720P", "1080P"),
                    "providerName" to "Admin Stream Config",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!hlsUrl.isNullOrBlank()) streamPayload["hlsUrl"] = hlsUrl.trim().take(1000)
                if (!mp4Url.isNullOrBlank()) streamPayload["mp4Url"] = mp4Url.trim().take(1000)
                if (!subtitleIdUrl.isNullOrBlank()) streamPayload["subtitleIdUrl"] = subtitleIdUrl.trim().take(1000)
                if (!subtitleEnUrl.isNullOrBlank()) streamPayload["subtitleEnUrl"] = subtitleEnUrl.trim().take(1000)
                streamRef.set(streamPayload).await()
            }
            writeAuditLog("SAVE_EPISODE", "episode", "$dramaId/$epId", "Episode ${episode.episodeNumber} VIP=${episode.vipOnly}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDemoCatalogToFirestore(): Result<Int> {
        return try {
            requireUserId()
            val dramas = DemoCatalogSeeder.buildDemoDramas()
            var count = 0
            for (drama in dramas) {
                val dRef = db.collection("dramas").document(drama.id)
                val existing = dRef.get().await()
                if (!existing.exists()) {
                    dRef.set(
                        mapOf(
                            "titleId" to drama.titleId,
                            "originalTitle" to drama.originalTitle,
                            "posterKey" to drama.posterKey,
                            "thumbnailKey" to drama.thumbnailKey,
                            "bannerKey" to drama.bannerKey,
                            "description" to drama.description,
                            "genres" to drama.genres,
                            "categoryPrimary" to drama.categoryPrimary,
                            "country" to drama.country,
                            "releaseYear" to drama.releaseYear,
                            "cast" to drama.cast,
                            "director" to drama.director,
                            "totalEpisodes" to drama.totalEpisodes,
                            "episodeDurationMinutes" to drama.episodeDurationMinutes,
                            "rating" to drama.rating,
                            "viewCount" to drama.viewCount,
                            "favoriteCount" to drama.favoriteCount,
                            "airingStatus" to drama.airingStatus,
                            "availableSubtitles" to drama.availableSubtitles,
                            "availableQualities" to drama.availableQualities,
                            "vipRequired" to drama.vipRequired,
                            "featured" to drama.featured,
                            "trending" to drama.trending,
                            "demoContent" to drama.demoContent,
                            "sortOrder" to drama.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    val episodes = DemoCatalogSeeder.buildDemoEpisodes(drama)
                    for (ep in episodes) {
                        val epRef = dRef.collection("episodes").document(ep.id)
                        epRef.set(
                            mapOf(
                                "dramaId" to drama.id,
                                "episodeNumber" to ep.episodeNumber,
                                "title" to ep.title,
                                "thumbnailKey" to ep.thumbnailKey,
                                "durationSeconds" to ep.durationSeconds,
                                "vipOnly" to ep.vipOnly,
                                "freePreview" to ep.freePreview,
                                "downloadAllowed" to ep.downloadAllowed,
                                "hasVideoSource" to ep.hasVideoSource,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        val stream = DemoCatalogSeeder.buildDemoStream(ep)
                        if (stream != null) {
                            epRef.collection("streams").document("primary").set(
                                mapOf(
                                    "episodeId" to ep.id,
                                    "hlsUrl" to (stream.hlsUrl ?: ""),
                                    "mp4Url" to (stream.mp4Url ?: ""),
                                    "qualities" to stream.qualities,
                                    "providerName" to stream.providerName,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                    count++
                }
            }
            if (count > 0) {
                writeAuditLog("SEED_DEMO_CATALOG", "dramas", "catalog", "Menyinkronkan $count drama demo ke Firestore")
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "dramas")
            Result.failure(e)
        }
    }

    suspend fun saveGlobalSettingsAdmin(
        announcement: String,
        maintenanceMode: Boolean,
        whatsappNumber: String
    ): Result<Unit> {
        val path = "app_settings/global"
        return try {
            requireUserId()
            db.collection("app_settings").document("global").set(
                mapOf(
                    "settingKey" to "global",
                    "appTitle" to "FUN DRAMA",
                    "announcement" to announcement.trim().take(500),
                    "maintenanceMode" to maintenanceMode,
                    "whatsappNumber" to whatsappNumber.trim().take(20),
                    "weeklyPriceIdr" to 50_000L,
                    "monthlyPriceIdr" to 250_000L,
                    "yearlyPriceIdr" to 750_000L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("UPDATE_GLOBAL_SETTINGS", "app_settings", "global", "Maintenance=$maintenanceMode")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAndTestApiProviderAdmin(
        providerName: String,
        baseUrl: String,
        rawApiKey: String,
        enabled: Boolean,
        cacheTtlMinutes: Int,
        testFirst: Boolean
    ): Result<String> {
        val path = "app_settings/api_provider"
        return try {
            requireUserId()
            val masked = if (rawApiKey.isNotBlank()) RetrofitDramaProviderAdapter.maskSecret(rawApiKey) else ""
            var syncStatus = if (enabled) "Siap Sinkronisasi" else "Mode Katalog Demo Aktif"
            var errorLog = ""

            if (testFirst && baseUrl.isNotBlank()) {
                val testRes = providerAdapter.testConnection(baseUrl, rawApiKey)
                testRes.fold(
                    onSuccess = { msg -> syncStatus = msg },
                    onFailure = { err ->
                        syncStatus = "Koneksi Gagal"
                        errorLog = err.localizedMessage ?: "Error koneksi"
                    }
                )
            }

            val payload = mutableMapOf<String, Any>(
                "settingKey" to "api_provider",
                "providerName" to providerName.trim().ifBlank { "Official Provider" }.take(80),
                "baseUrl" to baseUrl.trim().take(300),
                "hasApiKeyConfigured" to (rawApiKey.isNotBlank() || (BuildConfig.DRAMA_API_KEY.isNotBlank() && BuildConfig.DRAMA_API_KEY != "MY_DRAMA_API_KEY")),
                "enabled" to enabled,
                "cacheTtlMinutes" to cacheTtlMinutes.coerceIn(5, 1440),
                "lastSyncStatus" to syncStatus,
                "lastErrorLog" to errorLog.take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (masked.isNotBlank()) {
                payload["keyMasked"] = masked
            }
            db.collection("app_settings").document("api_provider").set(payload).await()
            writeAuditLog("UPDATE_API_PROVIDER", "app_settings", "api_provider", "Provider=$providerName status=$syncStatus")
            Result.success(syncStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncFromApiProviderAdmin(baseUrl: String, rawApiKey: String): Result<Int> {
        return try {
            requireUserId()
            val fetched = providerAdapter.fetchCatalog(baseUrl, rawApiKey).getOrThrow()
            var imported = 0
            for ((drama, episodes) in fetched) {
                saveDramaAdmin(drama, isNew = false).getOrThrow()
                for ((ep, stream) in episodes) {
                    saveEpisodeAndStreamAdmin(
                        dramaId = drama.id,
                        episode = ep,
                        hlsUrl = stream?.hlsUrl,
                        mp4Url = stream?.mp4Url,
                        subtitleIdUrl = stream?.subtitleIdUrl,
                        subtitleEnUrl = stream?.subtitleEnUrl
                    ).getOrThrow()
                }
                imported++
            }
            writeAuditLog("SYNC_API_CATALOG", "dramas", "provider", "Sinkronisasi $imported drama dari provider")
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/api_provider")
            Result.failure(e)
        }
    }

    private suspend fun writeAuditLog(action: String, targetType: String, targetId: String, details: String) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val email = auth.currentUser?.email ?: "admin@fundrama.id"
            val id = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
            db.collection("audit_logs").document(id).set(
                mapOf(
                    "actorUid" to uid,
                    "actorEmail" to email.take(160),
                    "action" to action.take(80),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Audit log failures should not mask primary result if non-admin
        }
    }
}
