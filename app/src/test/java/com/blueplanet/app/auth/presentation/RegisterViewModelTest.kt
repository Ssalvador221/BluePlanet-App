package com.blueplanet.app.auth.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.RegisterUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.blueplanet.app.core.model.User
import com.blueplanet.app.user.domain.UserRepository
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeRegisterAuthRepository(private val registerResult: Result<String>) : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = registerResult
    override fun logout() = Unit
}

private class FakeUserRepository : UserRepository {
    override fun observeUser(uid: String): Flow<User> = flowOf(User(uid, "", "", null))
    override suspend fun createProfile(uid: String, fullName: String, userName: String) = Result.Success(Unit)
    override suspend fun updateProfile(uid: String, fullName: String, userName: String, photoUrl: String?) =
        Result.Success(Unit)
}

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `successful registration emits Success`() = runTest {
        val useCase = RegisterUseCase(FakeRegisterAuthRepository(Result.Success("uid")), FakeUserRepository())
        val viewModel = RegisterViewModel(useCase)

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.register("João", "joao_silva", "a@b.com", "123456")
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
    }

    @Test
    fun `weak password maps to a friendly pt-BR message`() = runTest {
        val useCase = RegisterUseCase(
            FakeRegisterAuthRepository(Result.Failure(mockk<FirebaseAuthWeakPasswordException>(relaxed = true))),
            FakeUserRepository(),
        )
        val viewModel = RegisterViewModel(useCase)

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.register("João", "joao_silva", "a@b.com", "123")
            assertTrue(awaitItem() is UiState.Loading)
            val error = awaitItem() as UiState.Error
            assertTrue(error.message == "Digite uma senha com no mínimo 6 caracteres!")
        }
    }
}
