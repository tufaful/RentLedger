package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.core.database.entity.RentTermEntity
import com.example.core.database.entity.TenancyEntity
import com.example.core.database.entity.TenantEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TenantTenancyDao {

    @Query("SELECT * FROM tenants WHERE isArchived = 0 ORDER BY fullName ASC")
    fun observeActiveTenants(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants ORDER BY isArchived ASC, fullName ASC")
    fun observeAllTenants(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE id = :tenantId")
    fun observeTenant(tenantId: String): Flow<TenantEntity?>

    @Query("SELECT * FROM tenants WHERE id = :tenantId")
    suspend fun getTenantById(tenantId: String): TenantEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTenant(tenant: TenantEntity)

    @Update
    suspend fun updateTenant(tenant: TenantEntity)

    @Query("UPDATE tenants SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :tenantId")
    suspend fun setTenantArchived(tenantId: String, archived: Boolean, updatedAt: Long)

    @Query("SELECT * FROM tenancies ORDER BY startDateIso DESC")
    fun observeAllTenancies(): Flow<List<TenancyEntity>>

    @Query("SELECT * FROM tenancies WHERE status = 'ACTIVE' ORDER BY startDateIso DESC")
    fun observeActiveTenancies(): Flow<List<TenancyEntity>>

    @Query("SELECT * FROM tenancies WHERE status = 'ACTIVE'")
    suspend fun getActiveTenancies(): List<TenancyEntity>

    @Query("SELECT * FROM tenancies WHERE unitId = :unitId ORDER BY startDateIso DESC")
    fun observeTenanciesForUnit(unitId: String): Flow<List<TenancyEntity>>

    @Query("SELECT * FROM tenancies WHERE tenantId = :tenantId ORDER BY startDateIso DESC")
    fun observeTenanciesForTenant(tenantId: String): Flow<List<TenancyEntity>>

    @Query("SELECT * FROM tenancies WHERE unitId = :unitId AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveTenancyForUnit(unitId: String): TenancyEntity?

    @Query("SELECT * FROM tenancies WHERE id = :tenancyId")
    suspend fun getTenancyById(tenancyId: String): TenancyEntity?

    @Query("SELECT * FROM tenancies WHERE id = :tenancyId")
    fun observeTenancy(tenancyId: String): Flow<TenancyEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTenancy(tenancy: TenancyEntity)

    @Update
    suspend fun updateTenancy(tenancy: TenancyEntity)

    @Query("SELECT * FROM rent_terms WHERE tenancyId = :tenancyId ORDER BY effectiveFromIso DESC")
    fun observeRentTerms(tenancyId: String): Flow<List<RentTermEntity>>

    @Query(
        """
        SELECT * FROM rent_terms
        WHERE tenancyId = :tenancyId AND effectiveFromIso <= :asOfDateIso
        ORDER BY effectiveFromIso DESC LIMIT 1
        """
    )
    suspend fun getEffectiveRentTerm(tenancyId: String, asOfDateIso: String): RentTermEntity?

    @Query("SELECT * FROM rent_terms WHERE tenancyId = :tenancyId ORDER BY effectiveFromIso DESC LIMIT 1")
    suspend fun getLatestRentTerm(tenancyId: String): RentTermEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRentTerm(term: RentTermEntity)

    @Query("UPDATE rent_terms SET effectiveToIso = :effectiveToIso WHERE id = :termId")
    suspend fun closeRentTerm(termId: String, effectiveToIso: String)
}
