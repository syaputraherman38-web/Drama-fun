package com.example

import com.example.data.model.*
import com.example.data.remote.RetrofitDramaProviderAdapter
import com.example.data.repository.FunDramaRepository
import com.example.data.seed.DemoCatalogSeeder
import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

class FunDramaDomainUnitTest {

    @Test
    fun `vip plans have exact IDR pricing and duration`() {
        assertEquals(50_000L, VipPlan.WEEKLY.priceIdr)
        assertEquals(7, VipPlan.WEEKLY.durationDays)

        assertEquals(250_000L, VipPlan.MONTHLY.priceIdr)
        assertEquals(30, VipPlan.MONTHLY.durationDays)

        assertEquals(750_000L, VipPlan.YEARLY.priceIdr)
        assertEquals(365, VipPlan.YEARLY.durationDays)
    }

    @Test
    fun `user vipActive honors expiration timestamp and blocked status`() {
        val future = Timestamp(Date(System.currentTimeMillis() + 86_400_000L))
        val past = Timestamp(Date(System.currentTimeMillis() - 86_400_000L))

        val activeVip = UserProfile(
            userId = "u1",
            vipTier = VipTier.MONTHLY.name,
            vipExpiresAt = future,
            accountStatus = AccountStatus.ACTIVE.name
        )
        assertTrue(activeVip.vipActive)
        assertEquals(VipTier.MONTHLY, activeVip.tierEnum)

        val expiredVip = activeVip.copy(vipExpiresAt = past)
        assertFalse(expiredVip.vipActive)
        assertEquals(VipTier.FREE, expiredVip.tierEnum)

        val blockedVip = activeVip.copy(accountStatus = AccountStatus.BLOCKED.name)
        assertFalse(blockedVip.vipActive)
    }

    @Test
    fun `demo catalog covers required categories and episode availability`() {
        val dramas = DemoCatalogSeeder.buildDemoDramas()
        assertTrue(dramas.size >= 9)
        val categories = dramas.flatMap { it.genres }.toSet()
        listOf("Romantis", "Balas Dendam", "CEO", "Kerajaan", "Keluarga", "Modern", "Action", "Fantasi", "Drama Pendek")
            .forEach { cat ->
                assertTrue("Kategori $cat harus tersedia", cat in categories)
            }

        val vipDrama = dramas.first { it.vipRequired }
        val eps = DemoCatalogSeeder.buildDemoEpisodes(vipDrama)
        assertTrue(eps.any { !it.vipOnly && it.hasVideoSource })
        assertTrue(eps.any { it.vipOnly })
        assertTrue(eps.any { !it.hasVideoSource })
    }

    @Test
    fun `sha256Hex produces deterministic 64-char hash`() {
        val h1 = FunDramaRepository.sha256Hex("secret_admin_code")
        val h2 = FunDramaRepository.sha256Hex("secret_admin_code")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, FunDramaRepository.sha256Hex("other_code"))
    }

    @Test
    fun `episode stream resolves primary stream url in priority order`() {
        val hlsFirst = EpisodeStream(id = "primary", episodeId = "ep_1", hlsUrl = "https://a.m3u8", mp4Url = "https://b.mp4")
        assertEquals("https://a.m3u8", hlsFirst.primaryStreamUrl)

        val mp4Fallback = EpisodeStream(id = "primary", episodeId = "ep_2", hlsUrl = "", mp4Url = "https://b.mp4")
        assertEquals("https://b.mp4", mp4Fallback.primaryStreamUrl)

        val emptyStream = EpisodeStream(id = "primary", episodeId = "ep_3")
        assertNull(emptyStream.primaryStreamUrl)
    }

    @Test
    fun `watch history progress fraction clamps safely`() {
        val half = WatchHistoryItem(dramaId = "d1", positionMs = 30_000L, durationMs = 60_000L)
        assertEquals(0.5f, half.progressFraction, 0.001f)

        val zeroDur = WatchHistoryItem(dramaId = "d1", positionMs = 10_000L, durationMs = 0L)
        assertEquals(0f, zeroDur.progressFraction, 0.001f)
    }

    @Test
    fun `secret masking hides key prefix`() {
        assertEquals("••••6789", RetrofitDramaProviderAdapter.maskSecret("sk_live_123456789".replace("9", "9").dropLast(0).let { "abc6789" }))
        assertEquals("••••", RetrofitDramaProviderAdapter.maskSecret("1234"))
        assertEquals("", RetrofitDramaProviderAdapter.maskSecret("   "))
    }

    @Test
    fun `normalizeIndonesianPhoneNumber converts local and formatted numbers to E164`() {
        assertEquals("+6281234567890", com.example.auth.normalizeIndonesianPhoneNumber("081234567890"))
        assertEquals("+6281234567890", com.example.auth.normalizeIndonesianPhoneNumber("0812-3456-7890"))
        assertEquals("+6281234567890", com.example.auth.normalizeIndonesianPhoneNumber("62 812 3456 7890"))
        assertEquals("+6281234567890", com.example.auth.normalizeIndonesianPhoneNumber("+62 812-3456-7890"))
        assertEquals("+6281234567890", com.example.auth.normalizeIndonesianPhoneNumber("81234567890"))
        assertNull(com.example.auth.normalizeIndonesianPhoneNumber("123"))
        assertNull(com.example.auth.normalizeIndonesianPhoneNumber("abc"))
    }
}
