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
import com.example.domain.model.UnitStatus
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
class RentLedgerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var container: RentLedgerContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        container = RentLedgerContainer(context)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
    }

    @Test
    fun `navigate tabs and create property and tenant end to end`() {
        composeRule.setContent {
            RentLedgerTheme {
                RentLedgerApp(
                    container = container,
                    settings = UserSettings()
                )
            }
        }

        // Dashboard loads
        composeRule.waitUntilExactlyOneExists(hasTestTag("dashboard_noi_amount"), 5_000)
        composeRule.onNodeWithTag("dashboard_noi_amount").assertIsDisplayed()

        // Go to Properties and create a property
        composeRule.onNodeWithTag("nav_properties").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("add_property_button"), 5_000)
        composeRule.onNodeWithTag("add_property_button").performClick()
        composeRule.onNodeWithTag("property_name_input").performTextInput("Padma Villa")
        composeRule.onNodeWithTag("property_address_input").performTextInput("Dhanmondi 27, Dhaka")
        composeRule.onNodeWithTag("save_property_button").performClick()
        composeRule.waitUntilDoesNotExist(hasTestTag("property_name_input"), 10_000)
        composeRule.waitUntilExactlyOneExists(hasText("Padma Villa"), 10_000)
        composeRule.onNodeWithText("Padma Villa").assertIsDisplayed()

        // Go to Tenants and create a tenant
        composeRule.onNodeWithTag("nav_tenants").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("add_tenant_button"), 10_000)
        composeRule.onNodeWithTag("add_tenant_button").performClick()
        composeRule.onNodeWithTag("tenant_name_input").performTextInput("Rafiq Ahmed")
        composeRule.onNodeWithTag("tenant_mobile_input").performTextInput("01711223344")
        composeRule.onNodeWithTag("save_tenant_button").performClick()

        composeRule.waitUntilDoesNotExist(hasTestTag("tenant_name_input"), 10_000)
        composeRule.waitUntilExactlyOneExists(hasTestTag("tenants_list"), 10_000)
        composeRule.waitUntilExactlyOneExists(hasText("Rafiq Ahmed"), 10_000)
        composeRule.onNodeWithTag("tenants_list").performScrollToNode(hasText("Rafiq Ahmed"))
        composeRule.onNodeWithText("Rafiq Ahmed").assertIsDisplayed()
    }

    @Test
    fun `navigate to reports, settings, backup, and billing from more hub`() {
        runBlocking {
            val prop = container.portfolioRepository.saveProperty(name = "Test Tower", address = "Gulshan", propertyType = "Apartment", description = "", imageUri = null)
            val unit = container.portfolioRepository.saveUnit(propertyId = prop.id, unitNumber = "1B", floorNumber = "1", areaSqFt = 1100, bedrooms = 2, bathrooms = 2, defaultRentPoisha = 18000_00L, status = UnitStatus.VACANT, notes = "")
            val tenant = container.tenantRepository.saveTenant(fullName = "Zayed Khan", mobileNumber = "01812345678", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
            container.tenantRepository.createTenancy(unit.id, tenant.id, "2026-01-01", null, 18000_00L, 36000_00L, 5, null, "")
        }

        composeRule.setContent {
            RentLedgerTheme {
                RentLedgerApp(
                    container = container,
                    settings = UserSettings()
                )
            }
        }

        // Open Collect flow from TopBar
        composeRule.waitUntilExactlyOneExists(hasTestTag("top_collect_button"), 5_000)
        composeRule.onNodeWithTag("top_collect_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("payment_amount_input"), 5_000)
        composeRule.onNodeWithTag("payment_amount_input").performTextInput("5000")
        composeRule.onNodeWithTag("post_payment_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Payment Receipt Issued"), 5_000)
        composeRule.onNodeWithText("Payment Receipt Issued").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithTag("task_back_button").performClick()

        // Open More -> Reports -> Export CSV
        composeRule.waitUntilExactlyOneExists(hasTestTag("nav_more"), 5_000)
        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("more_list"), 5_000)
        composeRule.onNodeWithTag("more_list").performScrollToNode(hasTestTag("more_reports_item"))
        composeRule.onNodeWithTag("more_reports_item").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("export_csv_button"), 5_000)
        composeRule.onNodeWithTag("export_csv_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("task_back_button").performClick()

        // Open More -> Backup & Restore
        composeRule.waitUntilExactlyOneExists(hasTestTag("more_list"), 5_000)
        composeRule.onNodeWithTag("more_list").performScrollToNode(hasTestTag("more_backup_item"))
        composeRule.onNodeWithTag("more_backup_item").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("create_backup_button"), 5_000)
        composeRule.onNodeWithTag("create_backup_button").assertIsDisplayed()
        composeRule.onNodeWithTag("restore_backup_button").assertIsDisplayed()
        composeRule.onNodeWithTag("task_back_button").performClick()

        // Open More -> Settings
        composeRule.waitUntilExactlyOneExists(hasTestTag("more_list"), 5_000)
        composeRule.onNodeWithTag("more_list").performScrollToNode(hasTestTag("more_settings_item"))
        composeRule.onNodeWithTag("more_settings_item").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("lang_chip_bn"), 5_000)
        composeRule.onNodeWithTag("lang_chip_bn").assertIsDisplayed()
        composeRule.onNodeWithTag("enable_pin_button").assertIsDisplayed()
    }
}
