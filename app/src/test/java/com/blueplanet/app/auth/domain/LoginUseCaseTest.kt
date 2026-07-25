package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAuthRepository(
    private val loginResult: Result<Unit> = Result.Success(Unit),
) : AuthRepository {
    override val currentUserId: String? = "fake-uid"
    var lastEmail: String? = null
    var lastPassword: String? = null

    override fun observeAuthState(): Flow<Boolean> = flowOf(true)

    override suspend fun login(email: String, password: String): Result<Unit> {
        lastEmail = email
        lastPassword = password
        return loginResult
    }

    override suspend fun register(email: String, password: String): Result<String> =
        Result.Success("fake-uid")

    override fun logout() = Unit
}

class LoginUseCaseTest {

    @Test
    fun `blank email fails without calling the repository`() = runTest {
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(repository)

        val result = useCase(email = "", password = "123456")

        assertTrue(result is Result.Failure)
        assertEquals(null, repository.lastEmail)
    }

    @Test
    fun `valid credentials delegate to the repository`() = runTest {
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(repository)

        val result = useCase(email = "a@b.com", password = "123456")

        assertTrue(result is Result.Success)
        assertEquals("a@b.com", repository.lastEmail)
    }
}
