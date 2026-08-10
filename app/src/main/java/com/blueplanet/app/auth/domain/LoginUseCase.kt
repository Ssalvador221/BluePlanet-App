package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): Result<Unit> {
        if (email.isBlank() || password.isBlank()) {
            return Result.Failure(IllegalArgumentException("Preencha todos os campos solicitados!"))
        }
        return authRepository.login(email, password)
    }
}
