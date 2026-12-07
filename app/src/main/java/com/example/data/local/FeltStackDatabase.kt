package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TablePresetEntity::class, SessionHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FeltStackDatabase : RoomDatabase() {
    abstract fun tablePresetDao(): TablePresetDao
    abstract fun sessionHistoryDao(): SessionHistoryDao

    companion object {
        @Volatile
        private var instance: FeltStackDatabase? = null

        fun getInstance(context: Context): FeltStackDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FeltStackDatabase::class.java,
                    "feltstack_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
