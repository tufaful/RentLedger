package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.core.database.entity.ChargeAdjustmentEntity
import com.example.core.database.entity.ChargeEntity
import com.example.core.database.entity.UtilityMeterEntity
import com.example.core.database.entity.UtilityReadingEntity
import com.example.core.database.entity.UtilityTypeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BillingDao {

    @Query("SELECT * FROM utility_types WHERE isActive = 1 ORDER BY name ASC")
    fun observeUtilityTypes(): Flow<List<UtilityTypeEntity>>

    @Query("SELECT * FROM utility_types WHERE id = :id")
    suspend fun getUtilityTypeById(id: String): UtilityTypeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUtilityTypes(types: List<UtilityTypeEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUtilityType(type: UtilityTypeEntity)

    @Query("SELECT * FROM utility_meters WHERE unitId = :unitId AND isActive = 1")
    fun observeMetersForUnit(unitId: String): Flow<List<UtilityMeterEntity>>

    @Query("SELECT * FROM utility_meters WHERE isActive = 1")
    fun observeAllActiveMeters(): Flow<List<UtilityMeterEntity>>

    @Query("SELECT * FROM utility_meters WHERE unitId = :unitId AND utilityTypeId = :utilityTypeId LIMIT 1")
    suspend fun getMeter(unitId: String, utilityTypeId: String): UtilityMeterEntity?

    @Query("SELECT * FROM utility_meters WHERE id = :meterId")
    suspend fun getMeterById(meterId: String): UtilityMeterEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMeter(meter: UtilityMeterEntity)

    @Update
    suspend fun updateMeter(meter: UtilityMeterEntity)

    @Query("SELECT * FROM utility_readings WHERE meterId = :meterId ORDER BY billingMonth DESC")
    fun observeReadingsForMeter(meterId: String): Flow<List<UtilityReadingEntity>>

    @Query("SELECT * FROM utility_readings WHERE billingMonth = :billingMonth ORDER BY createdAt DESC")
    fun observeReadingsForMonth(billingMonth: String): Flow<List<UtilityReadingEntity>>

    @Query("SELECT * FROM utility_readings WHERE meterId = :meterId AND billingMonth < :billingMonth ORDER BY billingMonth DESC LIMIT 1")
    suspend fun getPreviousReading(meterId: String, billingMonth: String): UtilityReadingEntity?

    @Query("SELECT * FROM utility_readings WHERE meterId = :meterId AND billingMonth > :billingMonth ORDER BY billingMonth ASC LIMIT 1")
    suspend fun getNextReading(meterId: String, billingMonth: String): UtilityReadingEntity?

    @Query("SELECT * FROM utility_readings WHERE meterId = :meterId AND billingMonth = :billingMonth LIMIT 1")
    suspend fun getReadingForMonth(meterId: String, billingMonth: String): UtilityReadingEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReading(reading: UtilityReadingEntity)

    @Query("SELECT * FROM charges ORDER BY billingMonth DESC, createdAt DESC")
    fun observeAllCharges(): Flow<List<ChargeEntity>>

    @Query("SELECT * FROM charges WHERE billingMonth = :billingMonth ORDER BY createdAt DESC")
    fun observeChargesForMonth(billingMonth: String): Flow<List<ChargeEntity>>

    @Query("SELECT * FROM charges WHERE tenantId = :tenantId ORDER BY billingMonth DESC, createdAt DESC")
    fun observeChargesForTenant(tenantId: String): Flow<List<ChargeEntity>>

    @Query(
        """
        SELECT * FROM charges
        WHERE tenantId = :tenantId AND status IN ('UNPAID', 'PARTIAL')
        AND (netAmountPoisha - paidAmountPoisha) > 0
        ORDER BY dueDateIso ASC, createdAt ASC
        """
    )
    suspend fun getOpenChargesForTenant(tenantId: String): List<ChargeEntity>

    @Query("SELECT * FROM charges WHERE id = :chargeId")
    suspend fun getChargeById(chargeId: String): ChargeEntity?

    @Query("SELECT * FROM charges WHERE tenancyId = :tenancyId AND billingMonth = :billingMonth AND chargeKey = :chargeKey AND status != 'REVERSED' LIMIT 1")
    suspend fun getChargeByUniqueKey(tenancyId: String, billingMonth: String, chargeKey: String): ChargeEntity?

    @Query("SELECT * FROM charges WHERE tenancyId = :tenancyId AND billingMonth = :billingMonth AND chargeKey = :chargeKey LIMIT 1")
    suspend fun getAnyChargeByUniqueKey(tenancyId: String, billingMonth: String, chargeKey: String): ChargeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCharge(charge: ChargeEntity)

    @Update
    suspend fun updateCharge(charge: ChargeEntity)

    @Query("SELECT * FROM utility_readings WHERE chargeId = :chargeId LIMIT 1")
    suspend fun getReadingForCharge(chargeId: String): UtilityReadingEntity?

    @Query("DELETE FROM utility_readings WHERE id = :readingId")
    suspend fun deleteReadingById(readingId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChargeAdjustment(adjustment: ChargeAdjustmentEntity)

    @Query("SELECT * FROM charge_adjustments WHERE id = :adjId LIMIT 1")
    suspend fun getChargeAdjustmentById(adjId: String): ChargeAdjustmentEntity?

    @Query("SELECT * FROM charge_adjustments WHERE chargeId = :chargeId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestAdjustmentForCharge(chargeId: String): ChargeAdjustmentEntity?

    @Query("SELECT * FROM charge_adjustments WHERE chargeId = :chargeId ORDER BY createdAt DESC")
    fun observeAdjustmentsForCharge(chargeId: String): Flow<List<ChargeAdjustmentEntity>>
}
