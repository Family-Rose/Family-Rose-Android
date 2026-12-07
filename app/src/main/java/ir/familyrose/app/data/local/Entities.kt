package ir.familyrose.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val assignedMemberId: String?,
    val title: String,
    val scope: String = "personal",
    val isDaily: Boolean = true,
    val rotationEnabled: Boolean = false,
    val completedOnDate: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDirty: Boolean = false
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableName: String,
    val operation: String,
    val recordId: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)
