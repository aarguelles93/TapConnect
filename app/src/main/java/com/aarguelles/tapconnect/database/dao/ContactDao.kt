package com.aarguelles.tapconnect.database.dao

import androidx.room.*
import com.aarguelles.tapconnect.database.entities.ContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {

    @Query("SELECT * FROM contacts WHERE isUserContact = 1 LIMIT 1")
    suspend fun getUserContact(): ContactEntity?

    @Query("SELECT * FROM contacts WHERE isUserContact = 1 LIMIT 1")
    fun getUserContactFlow(): Flow<ContactEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity)

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Delete
    suspend fun deleteContact(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE isUserContact = 1")
    suspend fun deleteUserContact()

    @Query("SELECT * FROM contacts ORDER BY timestamp DESC")
    suspend fun getAllContacts(): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE id = :contactId")
    suspend fun getContactById(contactId: String): ContactEntity?
}