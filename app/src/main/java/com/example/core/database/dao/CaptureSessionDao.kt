package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.CaptureSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CaptureSessionDao {
    @Query("SELECT * FROM capture_sessions WHERE project_id = :projectId ORDER BY session_index ASC")
    fun observeSessionsForProject(projectId: String): Flow<List<CaptureSessionEntity>>

    @Query("SELECT * FROM capture_sessions WHERE project_id = :projectId ORDER BY session_index ASC")
    suspend fun getSessionsForProject(projectId: String): List<CaptureSessionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: CaptureSessionEntity)
}
