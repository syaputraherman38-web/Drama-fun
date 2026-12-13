package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.UserProfile
import com.example.data.model.VipTransaction
import com.example.data.seed.DemoCatalogSeeder
import com.example.ui.components.FunDramaBottomBar
import com.example.ui.components.MainNavTab
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.VipPackagesScreen
import com.example.ui.theme.FunDramaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FunDramaUnitAndUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom navigation displays 5 Indonesian tabs and discreet admin entry`() {
        var adminClicked = false
        var selectedTab: MainNavTab? = null
        composeRule.setContent {
            FunDramaTheme {
                FunDramaBottomBar(
                    currentRoute = MainNavTab.HOME.route,
                    onNavigateTab = { selectedTab = it },
                    onAdminEntryClick = { adminClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        listOf("Beranda", "Kategori", "Peringkat", "Favorit", "Profil").forEach { label ->
            composeRule.onNodeWithText(label).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("nav_tab_ranking").performClick()
        assertEquals(MainNavTab.RANKING, selectedTab)

        composeRule.onNodeWithTag("admin_entry_button").performClick()
        assertTrue(adminClicked)
    }

    @Test
    fun `ranking screen renders period tabs and drama entries`() {
        val dramas = DemoCatalogSeeder.buildDemoDramas()
        composeRule.setContent {
            FunDramaTheme {
                RankingScreen(dramas = dramas, onDramaClick = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Peringkat Drama").assertIsDisplayed()
        composeRule.onNodeWithText("Peringkat Harian").assertIsDisplayed()
        composeRule.onNodeWithText("Peringkat Mingguan").assertIsDisplayed()
        composeRule.onNodeWithText("Peringkat Bulanan").assertIsDisplayed()
        composeRule.onNodeWithText("Peringkat Tahunan").assertIsDisplayed()
    }

    @Test
    fun `vip packages screen renders all three IDR plans`() {
        composeRule.setContent {
            FunDramaTheme {
                VipPackagesScreen(
                    userProfile = UserProfile(userId = "u1", displayName = "Rina", email = "rina@example.com"),
                    transactions = emptyList(),
                    onBack = {},
                    onCreateTransaction = { plan ->
                        Result.success(
                            VipTransaction(
                                id = "tx1",
                                transactionCode = "FD-20261213-1234",
                                planId = plan.planId,
                                planName = plan.title,
                                amountIdr = plan.priceIdr,
                                durationDays = plan.durationDays
                            )
                        )
                    },
                    onOpenTransaction = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vip_plan_WEEKLY").assertIsDisplayed()
        composeRule.onNodeWithTag("vip_plan_MONTHLY").assertIsDisplayed()
        composeRule.onNodeWithTag("vip_plan_YEARLY").assertIsDisplayed()
        composeRule.onNodeWithText("Paket Mingguan").assertIsDisplayed()
        composeRule.onNodeWithText("Paket Bulanan").assertIsDisplayed()
        composeRule.onNodeWithText("Paket Tahunan").assertIsDisplayed()
    }

    @Test
    fun `auth screen displays phone OTP login and Google sign in options`() {
        composeRule.setContent {
            FunDramaTheme {
                com.example.auth.AuthScreen(
                    onAuthSuccess = {},
                    enableAutoSignIn = false
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phone_number_input").assertIsDisplayed()
        composeRule.onNodeWithTag("send_otp_button").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }
}
