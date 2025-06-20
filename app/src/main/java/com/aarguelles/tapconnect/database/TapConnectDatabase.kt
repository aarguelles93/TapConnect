package com.aarguelles.tapconnect.database

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aarguelles.tapconnect.database.dao.ContactDao
import com.aarguelles.tapconnect.database.dao.ContactHistoryDao
import com.aarguelles.tapconnect.database.dao.SettingsDao
import com.aarguelles.tapconnect.database.entities.ContactEntity
import com.aarguelles.tapconnect.database.entities.ContactHistoryEntity
import com.aarguelles.tapconnect.database.entities.SettingsEntity

@Database(
    entities = [
        ContactEntity::class,
        ContactHistoryEntity::class,
        SettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TapConnectDatabase : RoomDatabase() {

    abstract fun contactDao(): ContactDao
    abstract fun contactHistoryDao(): ContactHistoryDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: TapConnectDatabase? = null

        fun getDatabase(context: Context): TapConnectDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TapConnectDatabase::class.java,
                    "tapconnect_database"
                )
                    .fallbackToDestructiveMigration() // For development - remove in production
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}