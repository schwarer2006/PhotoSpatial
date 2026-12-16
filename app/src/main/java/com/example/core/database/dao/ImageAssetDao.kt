package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.ImageAssetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageAssetDao {
    @Query("SELECT * FROM image_assets WHERE project_id = :projectId ORDER BY captured_at DESC")
    fun observeAssetsForProject(projectId: String): Flow<List<ImageAssetEntity>>

    @Query("SELECT * FROM image_assets WHERE project_id = :projectId ORDER BY captured_at DESC")
    suspend fun getAssetsForProject(projectId: String): List<ImageAssetEntity>

    @Query("SELECT * FROM image_assets WHERE id = :assetId LIMIT 1")
    suspend fun getAssetById(assetId: String): ImageAssetEntity?

    @Query("SELECT COUNT(*) FROM image_assets WHERE project_id = :projectId")
    suspend fun countAssetsForProject(projectId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAsset(asset: ImageAssetEntity)

    @androidx.room.Update
    suspend fun updateAsset(asset: ImageAssetEntity)

    @Query("DELETE FROM image_assets WHERE id = :assetId")
    suspend fun deleteAssetById(assetId: String)
}
