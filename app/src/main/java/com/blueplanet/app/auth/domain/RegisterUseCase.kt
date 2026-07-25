package com.blueplanet.app.auth.domain

import com.blueplanet.app.core.Result
import com.blueplanet.app.user.domain.UserRepository
import javax.inject.Inject

class RegisterUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
) {
    suspend operator fun invoke(name: String, email: String, password: String): Result<Unit> {
        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            return Result.Failure(IllegalArgumentException("Preencha todos os campos solicitados!"))
        }
        return when (val registerResult = authRepository.register(email, password)) {
            is Result.Success -> userRepository.createProfile(uid = registerResult.data, name = name)
            is Result.Failure -> Result.Failure(registerResult.error)
        }
    }
}
