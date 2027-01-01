package com.osratube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.osratube.data.entity.IndexRoundState
import kotlinx.coroutines.flow.Flow

@Dao
interface IndexRoundStateDao {

    @Query("SELECT * FROM index_round_state WHERE id = 1 LIMIT 1")
    suspend fun getRoundState(): IndexRoundState?

    @Query("SELECT * FROM index_round_state WHERE id = 1 LIMIT 1")
    fun observeRoundState(): Flow<IndexRoundState?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoundState(state: IndexRoundState)

    @Query("DELETE FROM index_round_state")
    suspend fun clearRoundState()
}
