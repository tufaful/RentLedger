package com.example.feature.properties

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Property
import com.example.domain.model.PropertyFinancialSummary
import com.example.domain.model.Tenancy
import com.example.domain.model.Tenant
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PropertiesUiState(
    val summaries: List<PropertyFinancialSummary> = emptyList(),
    val allUnits: List<UnitItem> = emptyList(),
    val activeTenancies: List<Tenancy> = emptyList(),
    val tenants: List<Tenant> = emptyList(),
    val showArchived: Boolean = false,
    val archivedProperties: List<Property> = emptyList(),
    val errorMessage: String? = null,
    val isLoading: Boolean = true
)

class PropertiesViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val tenantRepository: TenantRepository
) : ViewModel() {

    private val showArchived = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val currentMonth = DateUtil.currentYearMonth()

    val uiState: StateFlow<PropertiesUiState> = combine(
        portfolioRepository.observePropertySummaries(currentMonth),
        portfolioRepository.observeAllProperties(),
        portfolioRepository.observeAllUnits(),
        tenantRepository.observeActiveTenancies(),
        tenantRepository.observeAllTenants(),
        showArchived,
        errorMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val summaries = values[0] as List<PropertyFinancialSummary>
        @Suppress("UNCHECKED_CAST")
        val allProps = values[1] as List<Property>
        @Suppress("UNCHECKED_CAST")
        val units = values[2] as List<UnitItem>
        @Suppress("UNCHECKED_CAST")
        val tenancies = values[3] as List<Tenancy>
        @Suppress("UNCHECKED_CAST")
        val tenants = values[4] as List<Tenant>
        val archivedToggle = values[5] as Boolean
        val err = values[6] as String?

        PropertiesUiState(
            summaries = summaries,
            allUnits = units,
            activeTenancies = tenancies,
            tenants = tenants,
            showArchived = archivedToggle,
            archivedProperties = allProps.filter { it.isArchived },
            errorMessage = err,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PropertiesUiState()
    )

    fun clearError() {
        errorMessage.value = null
    }

    fun toggleShowArchived(show: Boolean) {
        showArchived.value = show
    }

    fun saveProperty(
        id: String?,
        name: String,
        address: String,
        propertyType: String,
        description: String,
        imageUri: String?
    ) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.saveProperty(id, name, address, propertyType, description, imageUri)
            }.onFailure { errorMessage.value = it.message }
        }
    }

    fun archiveProperty(propertyId: String, archived: Boolean) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.archiveProperty(propertyId, archived)
            }.onFailure { errorMessage.value = it.message }
        }
    }

    fun saveUnit(
        id: String?,
        propertyId: String,
        unitNumber: String,
        floorNumber: String,
        areaSqFt: Int,
        bedrooms: Int,
        bathrooms: Int,
        rentText: String,
        status: UnitStatus,
        notes: String
    ) {
        val rentPoisha = MoneyFormatter.parseBdtToPoisha(rentText)
        if (rentPoisha == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid monthly rent amount",
                "সঠিক মাসিক ভাড়ার পরিমাণ লিখুন"
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                portfolioRepository.saveUnit(
                    id = id,
                    propertyId = propertyId,
                    unitNumber = unitNumber,
                    floorNumber = floorNumber,
                    areaSqFt = areaSqFt,
                    bedrooms = bedrooms,
                    bathrooms = bathrooms,
                    defaultRentPoisha = rentPoisha,
                    status = status,
                    notes = notes
                )
            }.onFailure { errorMessage.value = it.message }
        }
    }

    fun updateUnitStatus(unitId: String, status: UnitStatus) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.updateUnitStatus(unitId, status)
            }.onFailure { errorMessage.value = it.message }
        }
    }

    fun createTenancy(
        unitId: String,
        tenantId: String,
        startDateIso: String,
        endDateIso: String?,
        rentText: String,
        depositText: String,
        dueDay: Int,
        agreementNumber: String?,
        notes: String
    ) {
        val rentPoisha = MoneyFormatter.parseBdtToPoisha(rentText)
        val depositPoisha = MoneyFormatter.parseBdtToPoisha(depositText.ifBlank { "0" })
        if (rentPoisha == null || rentPoisha <= 0L) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid positive monthly rent",
                "সঠিক ধনাত্মক মাসিক ভাড়া লিখুন"
            )
            return
        }
        if (depositPoisha == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid security deposit amount",
                "সঠিক জামানতের পরিমাণ লিখুন"
            )
            return
        }
        val normalizedStartIso = DateUtil.normalizeIsoDateOrNull(startDateIso)
        if (normalizedStartIso == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid start date (YYYY-MM-DD)",
                "সঠিক শুরুর তারিখ লিখুন (YYYY-MM-DD)"
            )
            return
        }
        val normalizedEndIso = if (endDateIso.isNullOrBlank()) {
            null
        } else {
            DateUtil.normalizeIsoDateOrNull(endDateIso) ?: run {
                errorMessage.value = LocalizationHelper.localizedMsg(
                    "Enter a valid end date (YYYY-MM-DD)",
                    "সঠিক শেষ তারিখ লিখুন (YYYY-MM-DD)"
                )
                return
            }
        }
        if (normalizedEndIso != null && normalizedEndIso < normalizedStartIso) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "End date cannot be earlier than start date",
                "শেষ তারিখ শুরুর তারিখের আগে হতে পারবে না"
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                tenantRepository.createTenancy(
                    unitId = unitId,
                    tenantId = tenantId,
                    startDateIso = normalizedStartIso,
                    endDateIso = normalizedEndIso,
                    monthlyRentPoisha = rentPoisha,
                    securityDepositRequiredPoisha = depositPoisha,
                    dueDay = dueDay,
                    agreementNumber = agreementNumber,
                    agreementNotes = notes
                )
            }.onFailure { errorMessage.value = it.message }
        }
    }
}
