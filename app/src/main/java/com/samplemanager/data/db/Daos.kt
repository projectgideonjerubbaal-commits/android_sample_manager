package com.samplemanager.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SampleDao {
    @Query("SELECT * FROM samples")
    fun observeAll(): Flow<List<SampleEntity>>

    @Query("SELECT * FROM samples")
    suspend fun getAll(): List<SampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<SampleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: SampleEntity)

    @Query("DELETE FROM samples WHERE path = :path")
    suspend fun delete(path: String)

    @Query("DELETE FROM samples WHERE path LIKE :prefix || '%'")
    suspend fun deleteByFolderPrefix(prefix: String)

    @Query("DELETE FROM samples")
    suspend fun deleteAll()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAll(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE path = :path")
    suspend fun delete(path: String)
}

@Dao
interface SetDao {
    @Query("SELECT * FROM sets")
    fun observeAll(): Flow<List<SampleSetEntity>>

    @Query("SELECT * FROM sets")
    suspend fun getAll(): List<SampleSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(set: SampleSetEntity)

    @Query("DELETE FROM sets WHERE id = :id")
    suspend fun deleteSet(id: String)

    @Query("SELECT samplePath FROM set_entries WHERE setId = :setId")
    suspend fun getEntries(setId: String): List<String>

    @Query("INSERT OR REPLACE INTO set_entries(setId, samplePath) VALUES(:setId, :samplePath)")
    suspend fun addEntry(setId: String, samplePath: String)

    @Query("DELETE FROM set_entries WHERE setId = :setId AND samplePath = :samplePath")
    suspend fun removeEntry(setId: String, samplePath: String)

    @Query("DELETE FROM set_entries WHERE setId = :setId")
    suspend fun clearEntries(setId: String)
}
