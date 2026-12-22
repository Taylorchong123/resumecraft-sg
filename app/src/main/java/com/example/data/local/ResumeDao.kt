package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ResumeDao {
    @Query("SELECT * FROM resumes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ResumeEntity>>

    @Query("SELECT * FROM resumes WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ResumeEntity?>

    @Query("SELECT * FROM resumes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ResumeEntity?

    @Query("SELECT * FROM resumes ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<ResumeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ResumeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ResumeEntity>)

    @Query("DELETE FROM resumes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM resumes")
    suspend fun deleteAll()
}
