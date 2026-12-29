package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.PropertyEntity
import com.example.core.database.entity.UnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PropertyUnitDao {

    @Query("SELECT * FROM owner_profile LIMIT 1")
    fun observeOwnerProfile(): Flow<OwnerProfileEntity?>

    @Query("SELECT * FROM owner_profile LIMIT 1")
    suspend fun getOwnerProfile(): OwnerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnerProfile(profile: OwnerProfileEntity)

    @Query("SELECT * FROM properties WHERE isArchived = 0 ORDER BY name ASC")
    fun observeActiveProperties(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties ORDER BY isArchived ASC, name ASC")
    fun observeAllProperties(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties WHERE id = :propertyId")
    fun observeProperty(propertyId: String): Flow<PropertyEntity?>

    @Query("SELECT * FROM properties WHERE id = :propertyId")
    suspend fun getPropertyById(propertyId: String): PropertyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProperty(property: PropertyEntity)

    @Update
    suspend fun updateProperty(property: PropertyEntity)

    @Query("UPDATE properties SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :propertyId")
    suspend fun setPropertyArchived(propertyId: String, archived: Boolean, updatedAt: Long)

    @Query("SELECT * FROM units WHERE propertyId = :propertyId AND status != 'ARCHIVED' ORDER BY unitNumber ASC")
    fun observeUnitsForProperty(propertyId: String): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE propertyId = :propertyId AND status != 'ARCHIVED' ORDER BY unitNumber ASC")
    suspend fun getUnitsForProperty(propertyId: String): List<UnitEntity>

    @Query("SELECT * FROM units ORDER BY unitNumber ASC")
    fun observeAllUnits(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE id = :unitId")
    suspend fun getUnitById(unitId: String): UnitEntity?

    @Query("SELECT * FROM units WHERE id = :unitId")
    fun observeUnit(unitId: String): Flow<UnitEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUnit(unit: UnitEntity)

    @Update
    suspend fun updateUnit(unit: UnitEntity)

    @Query("UPDATE units SET status = :status, updatedAt = :updatedAt WHERE id = :unitId")
    suspend fun updateUnitStatus(unitId: String, status: String, updatedAt: Long)
}
