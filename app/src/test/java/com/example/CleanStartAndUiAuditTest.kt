package com.example

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.core.datastore.UserSettings
import com.example.core.designsystem.RentLedgerTheme
import com.example.di.RentLedgerContainer
import com.example.domain.model.UnitStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class CleanStartAndUiAuditTest {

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
    fun `fresh app starts empty with no demo data and no demo button in settings`() = runBlocking {
        assertEquals(0, container.portfolioRepository.observeAllProperties().first().size)
        assertEquals(0, container.tenantRepository.observeAllTenants().first().size)
        assertEquals(0, container.accountingRepository.observeJournalEntriesWithLines().first().size)

        composeRule.setContent {
            RentLedgerTheme {
                RentLedgerApp(
                    container = container,
                    settings = UserSettings()
                )
            }
        }

        // Navigate to More -> Settings and confirm only Clear All Data exists (no Load Demo Data button)
        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("more_list"), 5_000)
        composeRule.onNodeWithTag("more_list").performScrollToNode(hasTestTag("more_settings_item"))
        composeRule.onNodeWithTag("more_settings_item").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("settings_list"), 5_000)
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("clear_business_data_button"))
        composeRule.onNodeWithTag("clear_business_data_button").assertIsDisplayed()
        composeRule.onNodeWithTag("reset_demo_data_button").assertDoesNotExist()
        composeRule.onNodeWithText("Load Demo Data").assertDoesNotExist()
    }

    @Test
    fun `real property, tenant, payment, and expense update dashboard noi and cash book`() {
        val currentMonth = DateUtil.currentYearMonth()
        runBlocking {
            val prop = container.portfolioRepository.saveProperty(
                name = "Maple Residency",
                address = "Uttara, Dhaka",
                propertyType = "Residential",
                description = "",
                imageUri = null
            )
            val unit = container.portfolioRepository.saveUnit(
                propertyId = prop.id,
                unitNumber = "3B",
                floorNumber = "3",
                areaSqFt = 1150,
                bedrooms = 3,
                bathrooms = 2,
                defaultRentPoisha = 20000_00L,
                status = UnitStatus.VACANT,
                notes = ""
            )
            val tenant = container.tenantRepository.saveTenant(
                fullName = "Imran Hossain",
                mobileNumber = "01799001122",
                address = "Dhaka",
                photoUri = null,
                identityType = null,
                identityNumberMasked = null,
                emergencyContactName = null,
                emergencyContactPhone = null,
                notes = ""
            )
            container.tenantRepository.createTenancy(
                unitId = unit.id,
                tenantId = tenant.id,
                startDateIso = "$currentMonth-01",
                endDateIso = null,
                monthlyRentPoisha = 20000_00L,
                securityDepositRequiredPoisha = 40000_00L,
                dueDay = 5,
                agreementNumber = "AGR-101",
                agreementNotes = ""
            )
            container.billingRepository.generateMonthlyRentCharges(currentMonth)
            container.paymentRepository.receivePayment(
                tenantId = tenant.id,
                tenancyId = null,
                totalAmountPoisha = 20000_00L,
                paymentMethodCode = "CASH",
                referenceNumber = "RCP-101",
                transactionDateIso = DateUtil.todayIso(),
                notes = "",
                idempotencyKey = "clean-ui-pay-1"
            )
        }

        composeRule.setContent {
            RentLedgerTheme {
                RentLedgerApp(
                    container = container,
                    settings = UserSettings()
                )
            }
        }

        composeRule.waitUntilExactlyOneExists(hasTestTag("dashboard_noi_amount"), 5_000)
        composeRule.onNodeWithTag("dashboard_noi_amount").assertTextContains("৳ 20,000")

        // Record an ৳ 880 expense from Dashboard Speed-Dial FAB
        composeRule.onNodeWithTag("dashboard_fab_toggle").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("quick_action_expense"), 5_000)
        composeRule.onNodeWithTag("quick_action_expense").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("add_expense_button"), 5_000)
        composeRule.onNodeWithTag("add_expense_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("expense_title_input"), 5_000)
        composeRule.onNodeWithTag("expense_title_input").performTextInput("Roof Repair")
        composeRule.onNodeWithTag("expense_amount_input").performTextInput("880")
        composeRule.onNodeWithTag("save_expense_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("transaction_voucher_modal"), 5_000)
        composeRule.onNodeWithTag("voucher_done_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Roof Repair"), 5_000)

        // Dashboard NOI updates to ৳ 19,120
        composeRule.onNodeWithTag("task_back_button").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("৳ 19,120"), 5_000)
        composeRule.onNodeWithText("৳ 19,120").assertIsDisplayed()

        // Ledger Cash Book reflects posted expense
        composeRule.onNodeWithTag("nav_ledger").performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Cash Book"), 5_000)
        composeRule.onNodeWithText("Cash Book").performClick()
        composeRule.waitUntilExactlyOneExists(hasTestTag("cash_book_list"), 5_000)
        composeRule.onNodeWithText("Roof Repair", substring = true).assertIsDisplayed()
    }
}
