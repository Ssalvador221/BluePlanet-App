package com.blueplanet.app.user.domain

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import com.blueplanet.app.core.model.User

class ObserveUserProfileUseCase @Inject constructor(
    private val userRepository: UserRepository,
) {
    operator fun invoke(uid: String): Flow<User> = userRepository.observeUser(uid)
}
