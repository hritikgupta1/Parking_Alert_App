package com.hritik.parkingalert.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "parking_relations")
data class ParkingRelation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockingPlate: String,
    val blockedPlate: String,
    val photoText: String,
    val createdAt: Long,
    val expiresAt: Long,
    val active: Boolean = true
)

@Dao
interface ParkingDao {
    @Insert suspend fun insertRelation(relation: ParkingRelation): Long
    @Query("SELECT * FROM parking_relations WHERE active = 1 AND expiresAt > :now ORDER BY createdAt DESC") fun observeActiveRelations(now: Long): Flow<List<ParkingRelation>>
    @Query("SELECT * FROM parking_relations WHERE active = 1 AND expiresAt > :now AND UPPER(blockedPlate) = UPPER(:plate)") suspend fun blockersFor(plate: String, now: Long): List<ParkingRelation>
    @Query("SELECT * FROM parking_relations WHERE active = 1 AND expiresAt > :now AND UPPER(blockingPlate) = UPPER(:plate)") suspend fun blockedByMe(plate: String, now: Long): List<ParkingRelation>
    @Query("UPDATE parking_relations SET active = 0 WHERE expiresAt <= :now") suspend fun expireOld(now: Long)
    @Query("UPDATE parking_relations SET active = 0 WHERE id = :id") suspend fun closeRelation(id: Long)
}

@Database(entities = [ParkingRelation::class], version = 2, exportSchema = false)
abstract class ParkingDatabase : RoomDatabase() {
    abstract fun dao(): ParkingDao
    companion object {
        @Volatile private var INSTANCE: ParkingDatabase? = null
        fun get(context: Context): ParkingDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, ParkingDatabase::class.java, "parking_alert.db")
                .fallbackToDestructiveMigration()
                .build().also { INSTANCE = it }
        }
    }
}
