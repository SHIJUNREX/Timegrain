package com.timegrain.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, id")
    suspend fun all(): List<Category>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert
    suspend fun insert(c: Category): Long

    @Update
    suspend fun update(c: Category)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(s: Session): Long

    @Query("SELECT * FROM sessions ORDER BY startMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE startMillis >= :from AND startMillis < :to ORDER BY startMillis ASC")
    suspend fun range(from: Long, to: Long): List<Session>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun byId(id: Long): Session?

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
