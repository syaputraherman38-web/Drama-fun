package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.FunDramaRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.UserAppPreferences
import com.example.data.seed.DemoCatalogSeeder
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class RankingPeriod(val label: String, val multiplier: Double) {
    DAILY("Harian", 0.12),
    WEEKLY("Mingguan", 0.42),
    MONTHLY("Bulanan", 0.78),
    YEARLY("Tahunan", 1.0)
}

enum class RankingMetric(val label: String) {
    MOST_WATCHED("Paling Banyak Ditonton"),
    MOST_POPULAR("Paling Populer"),
    TOP_RATED("Rating Tertinggi"),
    MOST_FAVORITED("Paling Difavoritkan")
}

enum class CatalogSortMode(val label: String) {
    POPULAR("Terpopuler"),
    NEWEST("Terbaru"),
    HIGHEST_RATING("Rating Tertinggi")
}

sealed interface PlayerStreamState {
    data object Idle : PlayerStreamState
    data object Loading : PlayerStreamState
    data class Ready(
        val drama: Drama,
        val episode: Episode,
        val stream: EpisodeStream
    ) : PlayerStreamState
    data class VipLocked(val drama: Drama, val episode: Episode) : PlayerStreamState
    data class SourceUnavailable(val drama: Drama, val episode: Episode, val message: String) : PlayerStreamState
    data class Error(val message: String) : PlayerStreamState
}

@OptIn(ExperimentalCoroutinesApi::class)
class FunDramaViewModel(
    private val repository: FunDramaRepository,
    private val prefsRepository: PreferencesRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String,
    val currentUserPhoto: String?,
    val currentUserPhone: String? = null
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val appPreferences: StateFlow<UserAppPreferences> = prefsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserAppPreferences())

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat profil"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val firestoreDramas: StateFlow<UiState<List<Drama>>> = repository.observeDramas()
        .map<List<Drama>, UiState<List<Drama>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing dramas", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat katalog drama"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val fallbackDemoDramas: List<Drama> = DemoCatalogSeeder.buildDemoDramas()

    val dramas: StateFlow<List<Drama>> = firestoreDramas
        .map { state ->
            when (state) {
                is UiState.Success -> if (state.data.isNotEmpty()) state.data else fallbackDemoDramas
                is UiState.Loading -> fallbackDemoDramas
                is UiState.Error -> fallbackDemoDramas
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), fallbackDemoDramas)

    val isUsingSeededFirestoreCatalog: StateFlow<Boolean> = firestoreDramas
        .map { it is UiState.Success && it.data.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val favorites: StateFlow<List<FavoriteItem>> = repository.observeFavorites(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing favorites", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryItem>> = repository.observeWatchHistory(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing watch history", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = repository.observeNotifications(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing notifications", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userTransactions: StateFlow<List<VipTransaction>> = repository.observeUserTransactions(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing user transactions", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val globalSettings: StateFlow<GlobalSettings> = repository.observeGlobalSettings()
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(GlobalSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GlobalSettings())

    // --- SEARCH & FILTER ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Semua")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedYear = MutableStateFlow<Int?>(null)
    val selectedYear: StateFlow<Int?> = _selectedYear.asStateFlow()

    private val _minRating = MutableStateFlow(0.0)
    val minRating: StateFlow<Double> = _minRating.asStateFlow()

    private val _sortMode = MutableStateFlow(CatalogSortMode.POPULAR)
    val sortMode: StateFlow<CatalogSortMode> = _sortMode.asStateFlow()

    val filteredDramas: StateFlow<List<Drama>> = combine(
        dramas, _searchQuery, _selectedCategory, _selectedYear, _minRating
    ) { list, query, cat, year, minRat ->
        list.filter { drama ->
            val matchQuery = query.isBlank() ||
                drama.titleId.contains(query, ignoreCase = true) ||
                drama.originalTitle.contains(query, ignoreCase = true) ||
                drama.cast.any { it.contains(query, ignoreCase = true) } ||
                drama.genres.any { it.contains(query, ignoreCase = true) }
            val matchCat = cat == "Semua" ||
                drama.categoryPrimary.equals(cat, ignoreCase = true) ||
                drama.genres.any { it.equals(cat, ignoreCase = true) }
            val matchYear = year == null || drama.releaseYear == year
            val matchRating = drama.rating >= minRat
            matchQuery && matchCat && matchYear && matchRating
        }
    }.combine(_sortMode) { list, sort ->
        when (sort) {
            CatalogSortMode.POPULAR -> list.sortedByDescending { it.viewCount }
            CatalogSortMode.NEWEST -> list.sortedByDescending { it.releaseYear * 100 - it.sortOrder }
            CatalogSortMode.HIGHEST_RATING -> list.sortedByDescending { it.rating }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- DETAIL & EPISODES ---
    private val _selectedDramaId = MutableStateFlow<String?>(null)
    val selectedDramaEpisodes: StateFlow<List<Episode>> = _selectedDramaId
        .flatMapLatest { dramaId ->
            if (dramaId == null) flowOf(emptyList())
            else repository.observeEpisodes(dramaId)
                .map { eps ->
                    if (eps.isNotEmpty()) eps
                    else {
                        val d = dramas.value.firstOrNull { it.id == dramaId }
                        if (d != null && !isUsingSeededFirestoreCatalog.value) {
                            DemoCatalogSeeder.buildDemoEpisodes(d)
                        } else emptyList()
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val d = dramas.value.firstOrNull { it.id == dramaId }
                    emit(if (d != null) DemoCatalogSeeder.buildDemoEpisodes(d) else emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- PLAYER STREAM ---
    private val _playerStreamState = MutableStateFlow<PlayerStreamState>(PlayerStreamState.Idle)
    val playerStreamState: StateFlow<PlayerStreamState> = _playerStreamState.asStateFlow()

    // --- ADMIN SESSION ---
    private val _isAdminEligible = MutableStateFlow(false)
    val isAdminEligible: StateFlow<Boolean> = _isAdminEligible.asStateFlow()

    private val _adminSessionActive = MutableStateFlow(false)
    val adminSessionActive: StateFlow<Boolean> = _adminSessionActive.asStateFlow()

    private val _adminAuthError = MutableStateFlow<String?>(null)
    val adminAuthError: StateFlow<String?> = _adminAuthError.asStateFlow()

    private val _adminAuthLoading = MutableStateFlow(false)
    val adminAuthLoading: StateFlow<Boolean> = _adminAuthLoading.asStateFlow()

    val adminUsers: StateFlow<List<UserProfile>> = _adminSessionActive
        .flatMapLatest { active ->
            if (!active) flowOf(emptyList())
            else repository.observeAllUsersAdmin().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminTransactions: StateFlow<List<VipTransaction>> = _adminSessionActive
        .flatMapLatest { active ->
            if (!active) flowOf(emptyList())
            else repository.observeAllTransactionsAdmin().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminApiProvider: StateFlow<ApiProviderSettings> = _adminSessionActive
        .flatMapLatest { active ->
            if (!active) flowOf(ApiProviderSettings())
            else repository.observeApiProviderSettings().catch { emit(ApiProviderSettings()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ApiProviderSettings())

    val adminAuditLogs: StateFlow<List<AuditLog>> = _adminSessionActive
        .flatMapLatest { active ->
            if (!active) flowOf(emptyList())
            else repository.observeAuditLogsAdmin().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, currentUserName, currentUserEmail, currentUserPhoto, currentUserPhone)
            val eligible = repository.checkIsAdmin(currentUserId, currentUserEmail)
            _isAdminEligible.value = eligible
            if (eligible) {
                // Seed demo catalog into Firestore automatically for the owner on first boot if empty
                repository.seedDemoCatalogToFirestore()
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSelectedCategory(cat: String) { _selectedCategory.value = cat }
    fun setSelectedYear(year: Int?) { _selectedYear.value = year }
    fun setMinRating(rating: Double) { _minRating.value = rating }
    fun setSortMode(mode: CatalogSortMode) { _sortMode.value = mode }

    fun selectDrama(dramaId: String) {
        _selectedDramaId.value = dramaId
    }

    fun toggleFavorite(drama: Drama) {
        viewModelScope.launch {
            val isFav = favorites.value.any { it.dramaId == drama.id }
            repository.toggleFavorite(currentUserId, drama, isFav).fold(
                onSuccess = { added ->
                    _toastMessage.value = if (added) "${drama.titleId} ditambahkan ke Favorit" else "Dihapus dari Favorit"
                },
                onFailure = { err ->
                    _toastMessage.value = err.localizedMessage ?: "Gagal memperbarui favorit"
                }
            )
        }
    }

    fun loadEpisodeForPlayback(drama: Drama, episode: Episode) {
        viewModelScope.launch {
            _playerStreamState.value = PlayerStreamState.Loading
            val profile = (userProfileState.value as? UiState.Success)?.data
            val isVip = profile?.vipActive == true || _adminSessionActive.value

            if (episode.vipOnly && !isVip) {
                _playerStreamState.value = PlayerStreamState.VipLocked(drama, episode)
                return@launch
            }

            if (!episode.hasVideoSource) {
                _playerStreamState.value = PlayerStreamState.SourceUnavailable(
                    drama,
                    episode,
                    "Sumber video resmi belum tersedia untuk Episode ${episode.episodeNumber}. Hubungi Admin atau konfigurasikan penyedia API drama resmi."
                )
                return@launch
            }

            if (isUsingSeededFirestoreCatalog.value) {
                val res = repository.getEpisodeStream(drama.id, episode.id)
                res.fold(
                    onSuccess = { stream ->
                        if (stream == null || stream.primaryStreamUrl.isNullOrBlank()) {
                            _playerStreamState.value = PlayerStreamState.SourceUnavailable(
                                drama,
                                episode,
                                "Tautan streaming belum ditambahkan oleh Admin untuk episode ini."
                            )
                        } else {
                            repository.incrementDramaViewCount(drama.id)
                            _playerStreamState.value = PlayerStreamState.Ready(drama, episode, stream)
                        }
                    },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: "Gagal memuat stream"
                        if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
                            _playerStreamState.value = PlayerStreamState.VipLocked(drama, episode)
                        } else {
                            _playerStreamState.value = PlayerStreamState.Error(msg)
                        }
                    }
                )
            } else {
                val demoStream = DemoCatalogSeeder.buildDemoStream(episode)
                if (demoStream == null || demoStream.primaryStreamUrl.isNullOrBlank()) {
                    _playerStreamState.value = PlayerStreamState.SourceUnavailable(
                        drama,
                        episode,
                        "Sumber video demo tidak tersedia untuk episode ini."
                    )
                } else {
                    _playerStreamState.value = PlayerStreamState.Ready(drama, episode, demoStream)
                }
            }
        }
    }

    fun saveWatchProgress(drama: Drama, episode: Episode, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            repository.saveWatchProgress(currentUserId, drama, episode, positionMs, durationMs)
        }
    }

    fun removeWatchHistory(dramaId: String) {
        viewModelScope.launch {
            repository.deleteWatchHistoryItem(currentUserId, dramaId)
            _toastMessage.value = "Riwayat tontonan dihapus"
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notifId)
        }
    }

    fun updateProfileName(newName: String) {
        viewModelScope.launch {
            repository.updateUserProfileName(currentUserId, newName).fold(
                onSuccess = { _toastMessage.value = "Profil diperbarui" },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal memperbarui profil" }
            )
        }
    }

    // --- VIP & WHATSAPP PAYMENT ---
    suspend fun createVipTransaction(plan: VipPlan): Result<VipTransaction> {
        val profile = (userProfileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId, displayName = currentUserName, email = currentUserEmail)
        return repository.createVipTransaction(profile, plan)
    }

    fun submitPaymentConfirmation(
        txId: String,
        whatsappSent: Boolean,
        proofNote: String,
        proofPreviewBase64: String?
    ) {
        viewModelScope.launch {
            repository.submitPaymentConfirmation(txId, whatsappSent, proofNote, proofPreviewBase64).fold(
                onSuccess = { _toastMessage.value = "Konfirmasi pembayaran terkirim! Menunggu verifikasi Admin." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal mengirim konfirmasi" }
            )
        }
    }

    // --- PREFERENCES ---
    fun setOnboardingSeen(seen: Boolean) = viewModelScope.launch { prefsRepository.setOnboardingSeen(seen) }
    fun setAutoNext(enabled: Boolean) = viewModelScope.launch { prefsRepository.setAutoNextEpisode(enabled) }
    fun setNotifyDramas(enabled: Boolean) = viewModelScope.launch { prefsRepository.setNotifyNewDramas(enabled) }
    fun setNotifyVip(enabled: Boolean) = viewModelScope.launch { prefsRepository.setNotifyVipStatus(enabled) }
    fun setPreferredQuality(q: String) = viewModelScope.launch { prefsRepository.setPreferredQuality(q) }
    fun setPreferredSubtitle(sub: String) = viewModelScope.launch { prefsRepository.setPreferredSubtitle(sub) }
    fun setPlaybackSpeed(speed: Float) = viewModelScope.launch { prefsRepository.setPlaybackSpeed(speed) }

    // --- ADMIN ACTIONS ---
    fun authenticateAdmin(passcode: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _adminAuthLoading.value = true
            _adminAuthError.value = null
            repository.verifyOrSetAdminPasscode(passcode).fold(
                onSuccess = { valid ->
                    _adminAuthLoading.value = false
                    if (valid) {
                        _adminSessionActive.value = true
                        startAdminAutoTimeout()
                        onSuccess()
                    } else {
                        _adminAuthError.value = "Kode akses admin tidak valid."
                    }
                },
                onFailure = { err ->
                    _adminAuthLoading.value = false
                    _adminAuthError.value = err.localizedMessage ?: "Autentikasi admin gagal."
                }
            )
        }
    }

    private fun startAdminAutoTimeout() {
        viewModelScope.launch {
            delay(15 * 60 * 1000L) // 15-minute automatic admin session logout
            _adminSessionActive.value = false
        }
    }

    fun logoutAdminSession() {
        _adminSessionActive.value = false
    }

    fun approveTransaction(tx: VipTransaction) {
        viewModelScope.launch {
            repository.approveTransactionAdmin(tx).fold(
                onSuccess = { _toastMessage.value = "Transaksi ${tx.transactionCode} disetujui & VIP diaktifkan!" },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menyetujui transaksi" }
            )
        }
    }

    fun rejectTransaction(tx: VipTransaction, reason: String) {
        viewModelScope.launch {
            repository.rejectTransactionAdmin(tx, reason).fold(
                onSuccess = { _toastMessage.value = "Transaksi ${tx.transactionCode} ditolak." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menolak transaksi" }
            )
        }
    }

    fun updateUserVipManual(user: UserProfile, tier: VipTier, days: Int, status: AccountStatus) {
        viewModelScope.launch {
            repository.updateUserVipManualAdmin(user, tier, days, status).fold(
                onSuccess = { _toastMessage.value = "Status VIP ${user.displayName} diperbarui." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal memperbarui pengguna" }
            )
        }
    }

    fun saveDramaAdmin(drama: Drama, isNew: Boolean) {
        viewModelScope.launch {
            repository.saveDramaAdmin(drama, isNew).fold(
                onSuccess = { _toastMessage.value = "Drama '${drama.titleId}' berhasil disimpan." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menyimpan drama" }
            )
        }
    }

    fun deleteDramaAdmin(drama: Drama) {
        viewModelScope.launch {
            repository.deleteDramaAdmin(drama.id, drama.titleId).fold(
                onSuccess = { _toastMessage.value = "Drama '${drama.titleId}' dihapus." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menghapus drama" }
            )
        }
    }

    fun saveEpisodeAdmin(
        dramaId: String,
        episode: Episode,
        hlsUrl: String?,
        mp4Url: String?,
        subtitleIdUrl: String?,
        subtitleEnUrl: String?
    ) {
        viewModelScope.launch {
            repository.saveEpisodeAndStreamAdmin(dramaId, episode, hlsUrl, mp4Url, subtitleIdUrl, subtitleEnUrl).fold(
                onSuccess = { _toastMessage.value = "Episode ${episode.episodeNumber} disimpan." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menyimpan episode" }
            )
        }
    }

    fun seedDemoCatalogAdmin() {
        viewModelScope.launch {
            repository.seedDemoCatalogToFirestore().fold(
                onSuccess = { count ->
                    _toastMessage.value = if (count > 0) "$count drama demo disinkronkan ke database." else "Katalog demo sudah lengkap di database."
                },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menyinkronkan katalog demo" }
            )
        }
    }

    fun saveGlobalSettings(announcement: String, maintenance: Boolean, whatsapp: String) {
        viewModelScope.launch {
            repository.saveGlobalSettingsAdmin(announcement, maintenance, whatsapp).fold(
                onSuccess = { _toastMessage.value = "Pengaturan aplikasi disimpan." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menyimpan pengaturan" }
            )
        }
    }

    fun saveAndTestApiProvider(
        providerName: String,
        baseUrl: String,
        rawApiKey: String,
        enabled: Boolean,
        cacheTtlMinutes: Int,
        testFirst: Boolean
    ) {
        viewModelScope.launch {
            repository.saveAndTestApiProviderAdmin(providerName, baseUrl, rawApiKey, enabled, cacheTtlMinutes, testFirst).fold(
                onSuccess = { status -> _toastMessage.value = "Provider API: $status" },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal menguji provider API" }
            )
        }
    }

    fun syncApiCatalog(baseUrl: String, rawApiKey: String) {
        viewModelScope.launch {
            repository.syncFromApiProviderAdmin(baseUrl, rawApiKey).fold(
                onSuccess = { count -> _toastMessage.value = "$count drama berhasil disinkronkan dari API." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Sinkronisasi API gagal" }
            )
        }
    }

    fun rotateAdminPasscode(newCode: String) {
        viewModelScope.launch {
            repository.rotateAdminPasscode(newCode).fold(
                onSuccess = { _toastMessage.value = "Kode akses admin diperbarui." },
                onFailure = { _toastMessage.value = it.localizedMessage ?: "Gagal memperbarui kode" }
            )
        }
    }

    companion object {
        private const val TAG = "FunDramaVM"
    }
}
