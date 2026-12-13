package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.Drama
import com.example.data.model.Episode
import com.example.data.model.EpisodeStream
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RemoteDramaDto(
    val id: String,
    val titleId: String,
    val originalTitle: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val description: String = "",
    val genres: List<String> = emptyList(),
    val categoryPrimary: String = "Romantis",
    val releaseYear: Int = 2026,
    val cast: List<String> = emptyList(),
    val director: String = "",
    val totalEpisodes: Int = 1,
    val rating: Double = 8.5,
    val vipRequired: Boolean = false
)

@JsonClass(generateAdapter = true)
data class RemoteEpisodeDto(
    val id: String,
    val episodeNumber: Int,
    val title: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Int = 1800,
    val vipOnly: Boolean = false,
    val hlsUrl: String? = null,
    val dashUrl: String? = null,
    val mp4Url: String? = null,
    val subtitleIdUrl: String? = null,
    val subtitleEnUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteCatalogResponse(
    val dramas: List<RemoteDramaDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RemoteEpisodesResponse(
    val episodes: List<RemoteEpisodeDto> = emptyList()
)

interface OfficialDramaApiService {
    @GET("v1/dramas")
    suspend fun getCatalog(
        @Header("X-Api-Key") apiKey: String,
        @Query("category") category: String? = null,
        @Query("page") page: Int = 1
    ): RemoteCatalogResponse

    @GET("v1/dramas/trending")
    suspend fun getTrending(@Header("X-Api-Key") apiKey: String): RemoteCatalogResponse

    @GET("v1/dramas/search")
    suspend fun searchDramas(
        @Header("X-Api-Key") apiKey: String,
        @Query("q") query: String
    ): RemoteCatalogResponse

    @GET("v1/dramas/{dramaId}/episodes")
    suspend fun getEpisodes(
        @Header("X-Api-Key") apiKey: String,
        @Path("dramaId") dramaId: String
    ): RemoteEpisodesResponse
}

interface DramaProviderAdapter {
    val providerName: String
    suspend fun testConnection(baseUrl: String, apiKey: String): Result<String>
    suspend fun fetchCatalog(baseUrl: String, apiKey: String): Result<List<Pair<Drama, List<Pair<Episode, EpisodeStream?>>>>>
}

class RetrofitDramaProviderAdapter : DramaProviderAdapter {
    override val providerName: String
        get() = BuildConfig.DRAMA_PROVIDER.ifBlank { "Official Drama Provider" }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    override suspend fun testConnection(baseUrl: String, apiKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val cleanUrl = baseUrl.trim()
                if (!cleanUrl.startsWith("https://")) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Endpoint API wajib menggunakan HTTPS (contoh: https://api.provider.com/)")
                    )
                }
                val request = Request.Builder()
                    .url(cleanUrl.trimEnd('/') + "/v1/dramas?page=1")
                    .apply {
                        if (apiKey.isNotBlank()) addHeader("X-Api-Key", apiKey)
                    }
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        Result.success("Terhubung (HTTP ${response.code})")
                    } else {
                        Result.failure(IllegalStateException("Respons server HTTP ${response.code}"))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun fetchCatalog(
        baseUrl: String,
        apiKey: String
    ): Result<List<Pair<Drama, List<Pair<Episode, EpisodeStream?>>>>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = baseUrl.trim()
            if (!cleanUrl.startsWith("https://")) {
                return@withContext Result.failure(
                    IllegalArgumentException("Base URL provider belum dikonfigurasi dengan HTTPS")
                )
            }
            val normalizedBase = if (cleanUrl.endsWith("/")) cleanUrl else "$cleanUrl/"
            val service = Retrofit.Builder()
                .baseUrl(normalizedBase)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OfficialDramaApiService::class.java)

            val effectiveKey = apiKey.ifBlank {
                BuildConfig.DRAMA_API_KEY.takeUnless { it == "MY_DRAMA_API_KEY" } ?: ""
            }
            val catalog = service.getCatalog(effectiveKey)
            val mapped = catalog.dramas.map { dto ->
                val drama = Drama(
                    id = dto.id,
                    titleId = dto.titleId,
                    originalTitle = dto.originalTitle.ifBlank { dto.titleId },
                    posterKey = dto.posterUrl.ifBlank { "img_poster_ceo" },
                    thumbnailKey = dto.posterUrl.ifBlank { "img_poster_ceo" },
                    bannerKey = dto.bannerUrl.ifBlank { "img_hero_imperial" },
                    description = dto.description.ifBlank { "Drama China berlisensi resmi." },
                    genres = dto.genres.ifEmpty { listOf(dto.categoryPrimary) },
                    categoryPrimary = dto.categoryPrimary,
                    country = "China",
                    releaseYear = dto.releaseYear,
                    cast = dto.cast,
                    director = dto.director.ifBlank { "Sutradara Resmi" },
                    totalEpisodes = dto.totalEpisodes,
                    episodeDurationMinutes = 45,
                    rating = dto.rating,
                    viewCount = 0L,
                    favoriteCount = 0L,
                    airingStatus = "COMPLETED",
                    availableSubtitles = listOf("Indonesia", "English"),
                    availableQualities = listOf("360P", "480P", "720P", "1080P"),
                    vipRequired = dto.vipRequired,
                    featured = false,
                    trending = false,
                    demoContent = false,
                    sortOrder = 100
                )
                val eps = service.getEpisodes(effectiveKey, dto.id).episodes.map { epDto ->
                    val hasSource = !epDto.hlsUrl.isNullOrBlank() ||
                        !epDto.dashUrl.isNullOrBlank() ||
                        !epDto.mp4Url.isNullOrBlank()
                    val ep = Episode(
                        id = epDto.id,
                        dramaId = dto.id,
                        episodeNumber = epDto.episodeNumber,
                        title = epDto.title,
                        thumbnailKey = epDto.thumbnailUrl.ifBlank { drama.bannerKey },
                        durationSeconds = epDto.durationSeconds,
                        vipOnly = epDto.vipOnly,
                        freePreview = !epDto.vipOnly,
                        downloadAllowed = false,
                        hasVideoSource = hasSource
                    )
                    val stream = if (hasSource) {
                        EpisodeStream(
                            id = "primary",
                            episodeId = epDto.id,
                            hlsUrl = epDto.hlsUrl,
                            dashUrl = epDto.dashUrl,
                            mp4Url = epDto.mp4Url,
                            subtitleIdUrl = epDto.subtitleIdUrl,
                            subtitleEnUrl = epDto.subtitleEnUrl,
                            qualities = listOf("360P", "480P", "720P", "1080P"),
                            providerName = providerName
                        )
                    } else null
                    ep to stream
                }
                drama to eps
            }
            Result.success(mapped)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun maskSecret(secret: String): String {
            val trimmed = secret.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.length <= 4) "••••" else "••••${trimmed.takeLast(4)}"
        }
    }
}
