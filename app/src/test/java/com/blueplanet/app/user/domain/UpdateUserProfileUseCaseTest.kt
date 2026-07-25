package com.blueplanet.app.user.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeUserRepository : UserRepository {
    var updatedName: String? = null

    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "old-name", null))
    override suspend fun createProfile(uid: String, name: String): Result<Unit> = Result.Success(Unit)

    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit> {
        updatedName = name
        return Result.Success(Unit)
    }
}

class UpdateUserProfileUseCaseTest {

    @Test
    fun `updates the name when non-blank`() = runTest {
        val repository = FakeUserRepository()
        val useCase = UpdateUserProfileUseCase(repository)

        val result = useCase(uid = "u1", name = "Novo Nome", photoUrl = null)

        assertTrue(result is Result.Success)
        assertTrue(repository.updatedName == "Novo Nome")
    }

    @Test
    fun `rejects a blank name`() = runTest {
        val repository = FakeUserRepository()
        val useCase = UpdateUserProfileUseCase(repository)

        val result = useCase(uid = "u1", name = "  ", photoUrl = null)

        assertTrue(result is Result.Failure)
        assertTrue(repository.updatedName == null)
    }
}
