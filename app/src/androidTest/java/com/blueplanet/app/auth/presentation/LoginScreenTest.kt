package com.blueplanet.app.auth.presentation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.auth.domain.LoginUseCase
import com.blueplanet.app.core.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test

private class FakeAuthRepository : AuthRepository {
    override val currentUserId: String? = null
    override fun observeAuthState(): Flow<Boolean> = flowOf(false)
    override suspend fun login(email: String, password: String) = Result.Success(Unit)
    override suspend fun register(email: String, password: String) = Result.Success("uid")
    override fun logout() = Unit
}

class LoginScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `submitting with empty fields shows the validation message`() {
        composeTestRule.setContent {
            LoginScreen(
                onLoginSuccess = {},
                onNavigateToRegister = {},
                viewModel = LoginViewModel(LoginUseCase(FakeAuthRepository())),
            )
        }

        composeTestRule.onNodeWithText("Entrar").performClick()

        composeTestRule.onNodeWithTag("login_error_message").assertIsDisplayed()
    }
}
