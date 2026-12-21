package com.example

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.RentLedgerDatabase
import com.example.core.datastore.UserSettings
import com.example.core.designsystem.RentLedgerTheme
import com.example.di.RentLedgerContainer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class DemoAndTransactionAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var container: RentLedgerContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        container = RentLedgerContainer(context)
        runBlocking {
            container.settingsDataStore.setDemoSeeded(false)
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            container.settingsDataStore.setDemoSeeded(false)
        }
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
    }

    @Test
    fun `ui renders demo dashboard, properties, tenants, fixed cash book ledger tab, and settings demo reset`() {
        runBlocking {
            container.demoDataSeeder.seedIfFirstLaunch()
        }

        composeRule.setContent {
            RentLedgerTheme {
                RentLedgerApp(
                    container = container,
                    settings = UserSettings()
                )
            }
        }

        // Dashboard shows seeded demo KPIs (cash-basis NOI ৳ 51,300 & Tenant Advance ৳ 6,920)
        composeRule.waitUntilExactlyOneExists(hasTestTag("dashboard_noi_amount"), 5_000)
        composeRule.onNodeWithText("৳ 51,300").assertIsDisplayed()

        // Navigate to Properties -> verifies seeded Dhaka portfolio renders
        composeRule.onNodeWithTag("nav_properties").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Shapla Villa"), 5_000)
        composeRule.onNodeWithText("Shapla Villa").assertIsDisplayed()
        composeRule.onNodeWithText("Banani Heights").assertIsDisplayed()

        // Navigate to Tenants -> verifies seeded tenants render
        composeRule.onNodeWithTag("nav_tenants").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("tenants_list"), 5_000)
        composeRule.onNodeWithTag("tenants_list").performScrollToNode(hasText("Tariqul Islam"))
        composeRule.onNodeWithText("Tariqul Islam").assertIsDisplayed()

        // Navigate to Ledger -> Cash Book tab -> verifies entries render after account-code fix
        composeRule.onNodeWithTag("nav_ledger").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Cash Book"), 5_000)
        composeRule.onNodeWithText("Cash Book").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("cash_book_list"), 5_000)
        composeRule.onNodeWithTag("cash_book_list").performScrollToNode(hasText("Elevator Annual Servicing", substring = true))
        composeRule.onNodeWithText("Elevator Annual Servicing", substring = true).assertIsDisplayed()

        // Navigate to More -> Settings -> Reset Demo Data
        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("more_list"), 5_000)
        composeRule.onNodeWithTag("more_list").performScrollToNode(hasTestTag("more_settings_item"))
        composeRule.onNodeWithTag("more_settings_item").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("settings_list"), 5_000)
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("reset_demo_data_button"))
        composeRule.onNodeWithTag("reset_demo_data_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("confirm_reset_demo_button"), 5_000)
        composeRule.onNodeWithTag("confirm_reset_demo_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Realistic demo portfolio loaded and balanced."), 5_000)
        composeRule.onNodeWithText("Realistic demo portfolio loaded and balanced.").assertIsDisplayed()
    }

    @Test
    fun `quick action expense entry updates dashboard noi and contextual shortcuts work`() {
        runBlocking {
            container.demoDataSeeder.seedIfFirstLaunch()
        }

        composeRule.setContent {
            RentLedgerTheme {
                RentLedgerApp(
                    container = container,
                    settings = UserSettings()
                )
            }
        }

        // Initial Demo cash-basis NOI is ৳ 51,300; open Dashboard Speed-Dial FAB and tap "Expense"
        composeRule.waitUntilExactlyOneExists(hasTestTag("dashboard_fab_toggle"), 5_000)
        composeRule.onNodeWithTag("dashboard_fab_toggle").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("quick_action_expense"), 5_000)
        composeRule.onNodeWithTag("quick_action_expense").performClick()

        // Create & post a new ৳ 880 expense from ExpensesScreen
        composeRule.waitUntilExactlyOneExists(hasTestTag("add_expense_button"), 5_000)
        composeRule.onNodeWithTag("add_expense_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("expense_title_input"), 5_000)
        composeRule.onNodeWithTag("expense_title_input").performTextInput("Roof Waterproofing Patch")
        composeRule.onNodeWithTag("expense_amount_input").performTextInput("880")
        composeRule.onNodeWithTag("save_expense_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("transaction_voucher_modal"), 5_000)
        composeRule.onNodeWithTag("voucher_done_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Roof Waterproofing Patch"), 5_000)
        composeRule.onNodeWithText("Roof Waterproofing Patch").assertIsDisplayed()

        // Navigate back to Home -> NOI updates cleanly from ৳ 51,300 to ৳ 50,420
        composeRule.onNodeWithTag("task_back_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("৳ 50,420"), 5_000)
        composeRule.onNodeWithText("৳ 50,420").assertIsDisplayed()

        // Verify TopBar Expense icon button opens ExpensesScreen too
        composeRule.onNodeWithTag("top_expense_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("add_expense_button"), 5_000)
        composeRule.onNodeWithTag("task_back_button").performClick()

        // Verify Ledger search bar and shared TopBar Collect & Expense buttons are visible
        composeRule.onNodeWithTag("nav_ledger").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("ledger_search_input"), 5_000)
        composeRule.onNodeWithTag("top_collect_button").assertIsDisplayed()
        composeRule.onNodeWithTag("top_expense_button").assertIsDisplayed()

        // Verify PropertyDetail -> Add Expense contextual button opens Expenses pre-filtered
        composeRule.onNodeWithTag("nav_properties").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Shapla Villa"), 5_000)
        composeRule.onNodeWithText("Shapla Villa").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("property_detail_expense_button"), 5_000)
        composeRule.onNodeWithTag("property_detail_expense_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("add_expense_button"), 5_000)
        composeRule.onNodeWithTag("task_back_button").performClick()
        composeRule.onNodeWithTag("task_back_button").performClick()

        // Verify unassigned tenant (Mehedi Hasan) shows "Assign to Vacant Unit" directly on TenantDetailScreen
        composeRule.onNodeWithTag("nav_tenants").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("tenants_list"), 5_000)
        composeRule.onNodeWithTag("tenants_list").performScrollToNode(hasText("Mehedi Hasan"))
        composeRule.onNodeWithText("Mehedi Hasan").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("assign_tenant_to_unit_button"), 5_000)
        composeRule.onNodeWithTag("assign_tenant_to_unit_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("confirm_assign_vacant_unit"), 5_000)
    }
}
