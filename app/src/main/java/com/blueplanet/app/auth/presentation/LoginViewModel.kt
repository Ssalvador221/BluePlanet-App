package com.blueplanet.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.LoginUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val state: StateFlow<UiState<Unit>> = _state.asStateFlow()

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.value = UiState.Error("Preencha todos os campos solicitados!")
            return
        }
        viewModelScope.launch {
            _state.value = UiState.Loading
            when (val result = loginUseCase(email, password)) {
                is Result.Success -> _state.value = UiState.Success(Unit)
                is Result.Failure -> _state.value = UiState.Error(mapError(result.error))
            }
        }
    }

    private fun mapError(error: Throwable): String = when (error) {
        is FirebaseAuthInvalidCredentialsException -> "Email Inválido!"
        is IllegalArgumentException -> error.message ?: "Preencha todos os campos solicitados!"
        else -> "Erro ao fazer Login!"
    }
}
