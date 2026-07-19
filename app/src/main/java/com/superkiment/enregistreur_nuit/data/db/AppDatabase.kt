package com.kiment.nightrecorder.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SessionEntity::class, ClipEntity::class, NoiseSampleEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun clipDao(): ClipDao
    abstract fun noiseSampleDao(): NoiseSampleDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** 2.0 : catégorie de son par clip (ronflement / parole / autre). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clips ADD COLUMN category TEXT")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "night-recorder.db",
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
