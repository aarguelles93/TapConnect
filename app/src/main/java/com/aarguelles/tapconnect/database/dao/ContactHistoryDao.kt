package com.aarguelles.tapconnect.database.dao

import androidx.room.*
import com.aarguelles.tapconnect.database.entities.ContactHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactHistoryDao {

    @Query("SELECT * FROM contact_history ORDER BY receivedTimestamp DESC")
    suspend fun getAllHistory(): List<ContactHistoryEntity>

    @Query("SELECT * FROM contact_history ORDER BY receivedTimestamp DESC")
    fun getAllHistoryFlow(): Flow<List<ContactHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: ContactHistoryEntity)

    @Delete
    suspend fun deleteHistory(history: ContactHistoryEntity)

    @Query("DELETE FROM contact_history")
    suspend fun clearAllHistory()

    @Query("SELECT * FROM contact_history WHERE contactId = :contactId ORDER BY receivedTimestamp DESC LIMIT 1")
    suspend fun getLatestHistoryForContact(contactId: String): ContactHistoryEntity?

    @Query("SELECT COUNT(*) FROM contact_history")
    suspend fun getHistoryCount(): Int

    @Query("DELETE FROM contact_history WHERE historyId NOT IN (SELECT historyId FROM contact_history ORDER BY receivedTimestamp DESC LIMIT :limit)")
    suspend fun keepOnlyLatest(limit: Int = 50)
}