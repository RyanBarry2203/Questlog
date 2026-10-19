package com.ryanbarry.questlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [GameEntity::class, PlaySessionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class QuestlogDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun playSessionDao(): PlaySessionDao

    companion object {
        private const val DATABASE_NAME = "questlog.db"

        @Volatile
        private var instance: QuestlogDatabase? = null

        /** One database instance per process; opening several would waste memory and risk lock contention. */
        fun getInstance(context: Context): QuestlogDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuestlogDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
