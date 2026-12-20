package com.example.feature.navigation

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object PropertiesRoute
@Serializable data object TenantsRoute
@Serializable data object LedgerRoute
@Serializable data object MoreRoute

@Serializable data class PropertyDetailRoute(val propertyId: String)
@Serializable data class TenantDetailRoute(val tenantId: String)
@Serializable data class ReceivePaymentRoute(val preselectedTenantId: String? = null)
@Serializable data class MonthlyBillingRoute(val propertyId: String? = null)
@Serializable data object SecurityDepositRoute
@Serializable data class ExpensesRoute(val preselectedPropertyId: String? = null)
@Serializable data class ReportsRoute(val propertyId: String? = null)
@Serializable data object RemindersRoute
@Serializable data object BackupRestoreRoute
@Serializable data object SettingsRoute
