package com.blueplanet.app.user.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.User
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun observeUser(uid: String): Flow<User>
    suspend fun createProfile(uid: String, name: String): Result<Unit>
    suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit>
}
