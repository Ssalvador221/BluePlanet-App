package com.blueplanet.app.splash.presentation

import app.cash.turbine.test
import com.blueplanet.app.MainDispatcherRule
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.ObserveAuthStateUseCase
import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository(private val loggedIn: Boolean) : AuthRepository {
    override val currentUserId: String? = if (loggedIn) "u1" else null
    override fun observeAuthState(): Flow<Boolean> = flowOf(loggedIn)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("u1")
    override fun logout() = Unit
}

class SplashViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `reports true once the repository confirms a logged-in user`() = runTest {
        val viewModel = SplashViewModel(ObserveAuthStateUseCase(FakeAuthRepository(loggedIn = true)))

        viewModel.isLoggedIn.test {
            assertEquals(null, awaitItem())
            assertEquals(true, awaitItem())
        }
    }

    @Test
    fun `reports false when there is no logged-in user`() = runTest {
        val viewModel = SplashViewModel(ObserveAuthStateUseCase(FakeAuthRepository(loggedIn = false)))

        viewModel.isLoggedIn.test {
            assertEquals(null, awaitItem())
            assertEquals(false, awaitItem())
        }
    }
}
