package ai.jarvis.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "device_profile")
data class DeviceProfileEntity(
    @PrimaryKey val id: Int = 1,
    val deviceLabel: String,
    val androidApiLevel: Int,
    val appVersion: String,
    val updatedAtEpochMillis: Long
)
