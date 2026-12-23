package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CoverLetterDao {
    @Query("SELECT * FROM cover_letters ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CoverLetterEntity>>

    @Query("SELECT * FROM cover_letters WHERE resumeId = :resumeId ORDER BY updatedAt DESC")
    fun observeByResumeId(resumeId: String): Flow<List<CoverLetterEntity>>

    @Query("SELECT * FROM cover_letters WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CoverLetterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CoverLetterEntity)

    @Query("DELETE FROM cover_letters WHERE id = :id")
    suspend fun deleteById(id: String)
}
