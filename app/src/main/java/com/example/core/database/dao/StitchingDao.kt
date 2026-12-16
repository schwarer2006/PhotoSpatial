package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.core.database.entity.ImageRegistrationEntity
import com.example.core.database.entity.ImageTransformationEntity
import com.example.core.database.entity.PanoramaEntity
import com.example.core.database.entity.ProcessingJobEntity
import com.example.core.database.entity.StitchingResultEntity
import com.example.core.database.entity.StitchingRunEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StitchingDao {
    @Query("SELECT * FROM stitching_runs WHERE project_id = :projectId ORDER BY started_at DESC")
    fun observeRunsForProject(projectId: String): Flow<List<StitchingRunEntity>>

    @Query("SELECT * FROM stitching_runs WHERE project_id = :projectId ORDER BY started_at DESC LIMIT 1")
    fun observeLatestRunForProject(projectId: String): Flow<StitchingRunEntity?>

    @Query("SELECT * FROM stitching_runs WHERE id = :runId LIMIT 1")
    suspend fun getRunById(runId: String): StitchingRunEntity?

    @Upsert
    suspend fun upsertRun(run: StitchingRunEntity)

    @Upsert
    suspend fun upsertJob(job: ProcessingJobEntity)

    @Query("SELECT * FROM processing_jobs WHERE run_id = :runId ORDER BY updated_at DESC LIMIT 1")
    fun observeLatestJobForRun(runId: String): Flow<ProcessingJobEntity?>

    @Upsert
    suspend fun insertRegistrations(items: List<ImageRegistrationEntity>)

    @Query("SELECT * FROM image_registrations WHERE run_id = :runId ORDER BY accepted DESC, inliers DESC")
    fun observeRegistrationsForRun(runId: String): Flow<List<ImageRegistrationEntity>>

    @Query("SELECT * FROM image_registrations WHERE run_id = :runId ORDER BY accepted DESC, inliers DESC")
    suspend fun getRegistrationsForRun(runId: String): List<ImageRegistrationEntity>

    @Upsert
    suspend fun insertTransformations(items: List<ImageTransformationEntity>)

    @Query("SELECT * FROM image_transformations WHERE run_id = :runId")
    fun observeTransformationsForRun(runId: String): Flow<List<ImageTransformationEntity>>

    @Query("SELECT * FROM image_transformations WHERE run_id = :runId")
    suspend fun getTransformationsForRun(runId: String): List<ImageTransformationEntity>

    @Upsert
    suspend fun insertResult(result: StitchingResultEntity)

    @Query("SELECT * FROM stitching_results WHERE project_id = :projectId ORDER BY created_at DESC LIMIT 1")
    suspend fun getLatestResultForProject(projectId: String): StitchingResultEntity?

    @Query("SELECT * FROM panoramas WHERE project_id = :projectId ORDER BY created_at DESC")
    fun observePanoramasForProject(projectId: String): Flow<List<PanoramaEntity>>

    @Query("SELECT * FROM panoramas WHERE project_id = :projectId AND is_active = 1 ORDER BY created_at DESC LIMIT 1")
    fun observeActivePanorama(projectId: String): Flow<PanoramaEntity?>

    @Query("SELECT * FROM panoramas WHERE id = :panoramaId LIMIT 1")
    suspend fun getPanoramaById(panoramaId: String): PanoramaEntity?

    @Query("UPDATE panoramas SET is_active = 0 WHERE project_id = :projectId")
    suspend fun deactivatePanoramasForProject(projectId: String)

    @Upsert
    suspend fun insertPanorama(panorama: PanoramaEntity)
}
