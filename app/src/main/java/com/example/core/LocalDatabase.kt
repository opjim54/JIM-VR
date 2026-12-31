package com.example.core

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vr_notes")
data class VrNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "translation_history")
data class TranslationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceText: String,
    val translatedText: String,
    val enToBn: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface VrDao {
    @Query("SELECT * FROM vr_notes ORDER BY updatedAt DESC")
    fun observeNotes(): Flow<List<VrNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: VrNoteEntity)

    @Query("DELETE FROM vr_notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("SELECT * FROM translation_history ORDER BY createdAt DESC LIMIT 25")
    fun observeTranslations(): Flow<List<TranslationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslation(item: TranslationHistoryEntity)

    @Query("DELETE FROM translation_history")
    suspend fun clearTranslations()
}

@Database(
    entities = [VrNoteEntity::class, TranslationHistoryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AirXrDatabase : RoomDatabase() {
    abstract fun vrDao(): VrDao

    companion object {
        @Volatile
        private var INSTANCE: AirXrDatabase? = null

        fun getInstance(context: Context): AirXrDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AirXrDatabase::class.java,
                    "airxr_local.db",
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
    }
}
