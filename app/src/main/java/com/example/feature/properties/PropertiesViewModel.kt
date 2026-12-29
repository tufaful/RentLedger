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
    val searchQuery: String = "",
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val isLoading: Boolean = true
)

class PropertiesViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val tenantRepository: TenantRepository
) : ViewModel() {

    private val showArchived = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val currentMonth = DateUtil.currentYearMonth()

    val uiState: StateFlow<PropertiesUiState> = combine(
        portfolioRepository.observePropertySummaries(currentMonth),
        portfolioRepository.observeAllProperties(),
        portfolioRepository.observeAllUnits(),
        tenantRepository.observeActiveTenancies(),
        tenantRepository.observeAllTenants(),
        showArchived,
        searchQuery,
        errorMessage,
        statusMessage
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
        val query = values[6] as String
        val err = values[7] as String?
        val status = values[8] as String?

        PropertiesUiState(
            summaries = summaries,
            allUnits = units,
            activeTenancies = tenancies,
            tenants = tenants,
            showArchived = archivedToggle,
            archivedProperties = allProps.filter { it.isArchived },
            searchQuery = query,
            errorMessage = err,
            statusMessage = status,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PropertiesUiState()
    )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun showError(message: String) {
        errorMessage.value = message
    }

    fun clearError() {
        errorMessage.value = null
        statusMessage.value = null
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
        imageUri: String?,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.saveProperty(id, name, address, propertyType, description, imageUri)
            }.onSuccess {
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to save property",
                    "প্রপার্টি সংরক্ষণ করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun archiveProperty(
        propertyId: String,
        archived: Boolean,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.archiveProperty(propertyId, archived)
            }.onSuccess {
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Unable to update property status",
                    "প্রপার্টির অবস্থা পরিবর্তন করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun archiveUnit(unitId: String) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.archiveUnit(unitId)
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Unit archived.",
                    "ইউনিট আর্কাইভ হয়েছে।"
                )
            }.onFailure {
                errorMessage.value = it.message
            }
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
        notes: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val rentPoisha = MoneyFormatter.parseBdtToPoisha(rentText)
        if (rentPoisha == null || rentPoisha <= 0L) {
            val msg = LocalizationHelper.localizedMsg(
                "Enter a valid monthly rent amount",
                "সঠিক মাসিক ভাড়ার পরিমাণ লিখুন"
            )
            onResult(false, msg)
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
            }.onSuccess {
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to save unit",
                    "ইউনিট সংরক্ষণ করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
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
        notes: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val rentPoisha = MoneyFormatter.parseBdtToPoisha(rentText)
        val depositPoisha = MoneyFormatter.parseBdtToPoisha(depositText.ifBlank { "0" })
        if (rentPoisha == null || rentPoisha <= 0L) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid positive monthly rent",
                    "সঠিক ধনাত্মক মাসিক ভাড়া লিখুন"
                )
            )
            return
        }
        if (depositPoisha == null || depositPoisha < 0L) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid security deposit amount",
                    "সঠিক জামানতের পরিমাণ লিখুন"
                )
            )
            return
        }
        val normalizedStartIso = DateUtil.normalizeIsoDateOrNull(startDateIso)
        if (normalizedStartIso == null) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid start date",
                    "সঠিক শুরুর তারিখ নির্বাচন করুন"
                )
            )
            return
        }
        val normalizedEndIso = if (endDateIso.isNullOrBlank()) {
            null
        } else {
            DateUtil.normalizeIsoDateOrNull(endDateIso) ?: run {
                onResult(
                    false,
                    LocalizationHelper.localizedMsg(
                        "Enter a valid end date",
                        "সঠিক শেষ তারিখ নির্বাচন করুন"
                    )
                )
                return
            }
        }
        if (normalizedEndIso != null && normalizedEndIso < normalizedStartIso) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "End date cannot be earlier than start date",
                    "শেষ তারিখ শুরুর তারিখের আগে হতে পারবে না"
                )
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
            }.onSuccess {
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to create tenancy",
                    "ভাড়া চুক্তি তৈরি করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }
}
