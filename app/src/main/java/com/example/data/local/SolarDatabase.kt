package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SolarProjectEntity::class,
        ApplianceEntity::class,
        SystemConfigurationEntity::class,
        PendingCloudDeleteEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class SolarDatabase : RoomDatabase() {
    abstract fun solarProjectDao(): SolarProjectDao

    companion object {
        @Volatile
        private var INSTANCE: SolarDatabase? = null

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE system_configurations ADD COLUMN dailyGhiKwhM2 REAL")
                db.execSQL("ALTER TABLE system_configurations ADD COLUMN optimalTiltDeg INTEGER")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE solar_projects ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE solar_projects ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE solar_projects ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS pending_cloud_deletes (cloudId TEXT NOT NULL PRIMARY KEY, ownerUserId TEXT NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): SolarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SolarDatabase::class.java,
                    "helioplan_solar.db"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
