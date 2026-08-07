package com.blueplanet.app.user.domain

import com.blueplanet.app.core.Result
import javax.inject.Inject

class UpdateUserProfileUseCase @Inject constructor(
    private val userRepository: UserRepository,
) {
    suspend operator fun invoke(uid: String, fullName: String, userName: String, photoUrl: String?): Result<Unit> {
        if (fullName.isBlank()) {
            return Result.Failure(IllegalArgumentException("Nome não pode ser vazio!"))
        }
        return userRepository.updateProfile(uid, fullName, userName, photoUrl)
    }
}
