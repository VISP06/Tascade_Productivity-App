package com.example.tascade.data

import com.example.tascade.model.FocusSession
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    fun getAllSessions(): Flow<List<FocusSession>>

    fun getSessionsSince(fromMillis: Long): Flow<List<FocusSession>>

    suspend fun insertSession(session: FocusSession)
}