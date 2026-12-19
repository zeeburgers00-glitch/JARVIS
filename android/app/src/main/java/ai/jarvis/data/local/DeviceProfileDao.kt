package ai.jarvis.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceProfileDao {
    @Query("SELECT * FROM device_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<DeviceProfileEntity?>

    @Upsert
    suspend fun save(profile: DeviceProfileEntity)

    @Query("DELETE FROM device_profile")
    suspend fun clear()
}
