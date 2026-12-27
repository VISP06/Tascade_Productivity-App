package com.example.tascade.data

import com.example.tascade.model.FocusSession
import kotlinx.coroutines.flow.Flow

class OfflineSessionRepository(private val sessionDao: SessionDao) : SessionRepository {
    override fun getAllSessions(): Flow<List<FocusSession>> = sessionDao.getAllSessions()

    override fun getSessionsSince(fromMillis: Long): Flow<List<FocusSession>> = sessionDao.getSessionsSince(fromMillis)

    override suspend fun insertSession(session: FocusSession) = sessionDao.insertSession(session)
}