package com.blueplanet.app.media.domain

import android.net.Uri
import com.blueplanet.app.core.Result
import javax.inject.Inject

class UploadImageUseCase @Inject constructor(
    private val imageRepository: ImageRepository,
) {
    suspend operator fun invoke(uri: Uri, folder: String): Result<String> =
        imageRepository.upload(uri, folder)
}
