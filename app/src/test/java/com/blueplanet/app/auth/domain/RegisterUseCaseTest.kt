package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.user.domain.UserRepository
import com.blueplanet.app.core.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

private class RegisterFakeAuthRepository : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String): Result<Unit> = Result.Success(Unit)
    override suspend fun register(email: String, password: String): Result<String> = Result.Success("new-uid")
    override fun logout() = Unit
}

private class FakeUserRepository : UserRepository {
    var createdUid: String? = null
    var createdFullName: String? = null

    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "", "", null))

    override suspend fun createProfile(uid: String, fullName: String, userName: String): Result<Unit> {
        createdUid = uid
        createdFullName = fullName
        return Result.Success(Unit)
    }

    override suspend fun updateProfile(uid: String, fullName: String, userName: String, photoUrl: String?): Result<Unit> =
        Result.Success(Unit)
}

class RegisterUseCaseTest {

    @Test
    fun `successful auth registration creates the Firestore profile`() = runTest {
        val authRepository = RegisterFakeAuthRepository()
        val userRepository = FakeUserRepository()
        val useCase = RegisterUseCase(authRepository, userRepository)

        val result = useCase(fullName = "João", userName = "joao_silva", email = "joao@x.com", password = "123456")

        assertTrue(result is Result.Success)
        assertTrue(userRepository.createdUid == "new-uid")
        assertTrue(userRepository.createdFullName == "João")
    }

    @Test
    fun `blank name fails before touching either repository`() = runTest {
        val userRepository = FakeUserRepository()
        val useCase = RegisterUseCase(RegisterFakeAuthRepository(), userRepository)

        val result = useCase(fullName = "", userName = "joao_silva", email = "joao@x.com", password = "123456")

        assertTrue(result is Result.Failure)
        assertTrue(userRepository.createdUid == null)
    }

    @Test
    fun `blank userName fails before touching either repository`() = runTest {
        val userRepository = FakeUserRepository()
        val useCase = RegisterUseCase(RegisterFakeAuthRepository(), userRepository)

        val result = useCase(fullName = "João", userName = "", email = "joao@x.com", password = "123456")

        assertTrue(result is Result.Failure)
        assertTrue(userRepository.createdUid == null)
    }
}
