package com.aarguelles.tapconnect.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey
    val settingKey: String,
    val settingValue: String,
    val lastUpdated: Long = System.currentTimeMillis()
) {
    companion object {
        // Helper functions for boolean settings
        fun createBooleanSetting(key: String, value: Boolean): SettingsEntity {
            return SettingsEntity(
                settingKey = key,
                settingValue = value.toString()
            )
        }

        fun getBooleanValue(entity: SettingsEntity, defaultValue: Boolean = false): Boolean {
            return entity.settingValue.toBooleanStrictOrNull() ?: defaultValue
        }
    }
}