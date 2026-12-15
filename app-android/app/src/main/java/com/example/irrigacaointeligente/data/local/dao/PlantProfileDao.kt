package com.example.irrigacaointeligente.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.irrigacaointeligente.data.local.entity.PlantProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<PlantProfileEntity>)

    @Upsert
    suspend fun saveProfile(profile: PlantProfileEntity)

    @Query("SELECT * FROM plant_profiles ORDER BY name ASC")
    fun observeAll(): Flow<List<PlantProfileEntity>>

    @Query("SELECT COUNT(*) FROM plant_profiles")
    suspend fun count(): Int

    @Query("SELECT * FROM plant_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<PlantProfileEntity?>

    @Query("SELECT * FROM plant_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveProfile(): PlantProfileEntity?

    @Transaction
    suspend fun setActiveProfile(profileId: Long) {
        deactivateAll()
        activateById(profileId)
    }

    @Query("UPDATE plant_profiles SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE plant_profiles SET isActive = 1 WHERE id = :profileId")
    suspend fun activateById(profileId: Long)
}