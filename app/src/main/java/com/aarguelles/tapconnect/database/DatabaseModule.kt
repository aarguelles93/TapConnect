package com.aarguelles.tapconnect.database

import android.content.Context

/**
 * Simple database module for providing database instances
 * Can be replaced with Dagger/Hilt in the future if needed
 */
object DatabaseModule {

    @Volatile
    private var database: TapConnectDatabase? = null

    fun provideDatabase(context: Context): TapConnectDatabase {
        return database ?: synchronized(this) {
            val instance = TapConnectDatabase.getDatabase(context)
            database = instance
            instance
        }
    }

    fun provideContactDao(context: Context) = provideDatabase(context).contactDao()
    fun provideContactHistoryDao(context: Context) = provideDatabase(context).contactHistoryDao()
    fun provideSettingsDao(context: Context) = provideDatabase(context).settingsDao()
}