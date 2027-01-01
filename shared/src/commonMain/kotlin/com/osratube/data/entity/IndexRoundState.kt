package com.osratube.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.osratube.core.util.nowMillis

/**
 * Single-row global state for the round-based channel indexing engine and its circuit breaker.
 */
@Entity(tableName = "index_round_state")
data class IndexRoundState(
    @PrimaryKey val id: Int = 1,
    val circuitOpenUntil: Long = 0L,
    val lastRoundStartedAt: Long = 0L,
    val lastRoundCompletedAt: Long = 0L,
    val consecutiveRoundFailures: Int = 0,
    val updatedAt: Long = nowMillis()
)
