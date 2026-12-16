package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.AuditEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditEventDao {
    @Query("SELECT * FROM audit_events WHERE project_id = :projectId ORDER BY timestamp DESC")
    fun observeEventsForProject(projectId: String): Flow<List<AuditEventEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: AuditEventEntity)
}
