package com.blueplanet.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.RegisterUseCase
import com.blueplanet.app.core.Result
import com.blueplanet.app.core.UiState
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val state: StateFlow<UiState<Unit>> = _state.asStateFlow()

    fun register(fullName: String, userName: String, email: String, password: String) {
        viewModelScope.launch {
            _state.value = UiState.Loading
            when (val result = registerUseCase(fullName, userName, email, password)) {
                is Result.Success -> _state.value = UiState.Success(Unit)
                is Result.Failure -> _state.value = UiState.Error(mapError(result.error))
            }
        }
    }

    private fun mapError(error: Throwable): String = when (error) {
        is FirebaseAuthWeakPasswordException -> "Digite uma senha com no mínimo 6 caracteres!"
        is FirebaseAuthUserCollisionException -> "Email já utilizado, Utilize outro Email!"
        is FirebaseAuthInvalidCredentialsException -> "Email Inválido!"
        is IllegalArgumentException -> error.message ?: "Preencha todos os campos solicitados!"
        else -> "Erro ao cadastrar Usuário!"
    }
}
