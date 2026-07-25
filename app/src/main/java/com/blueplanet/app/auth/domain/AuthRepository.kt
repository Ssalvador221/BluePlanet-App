package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUserId: String?
    fun observeAuthState(): Flow<Boolean>
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun register(email: String, password: String): Result<String>
    fun logout()
}
