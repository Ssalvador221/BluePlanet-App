package com.blueplanet.app.auth.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.LoginUseCase
import com.blueplanet.app.core.UiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository(private val loginSucceeds: Boolean) : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String) =
        if (loginSucceeds) com.blueplanet.app.core.Result.Success(Unit)
        else com.blueplanet.app.core.Result.Failure(IllegalStateException("Erro ao fazer Login!"))
    override suspend fun register(email: String, password: String) =
        com.blueplanet.app.core.Result.Success("uid")
    override fun logout() = Unit
}

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `successful login emits Success`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository(loginSucceeds = true)))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.login("a@b.com", "123456")
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Success)
        }
    }

    @Test
    fun `failed login emits Error`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository(loginSucceeds = false)))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.login("a@b.com", "123456")
            assertTrue(awaitItem() is UiState.Loading)
            assertTrue(awaitItem() is UiState.Error)
        }
    }

    @Test
    fun `blank fields emit Error without a Loading state`() = runTest {
        val viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository(loginSucceeds = true)))

        viewModel.state.test {
            assertTrue(awaitItem() is UiState.Idle)
            viewModel.login("", "")
            assertTrue(awaitItem() is UiState.Error)
        }
    }
}
