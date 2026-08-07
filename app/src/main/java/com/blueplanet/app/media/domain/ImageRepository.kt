package com.blueplanet.app.media.domain

import android.net.Uri
import com.blueplanet.app.core.Result

interface ImageRepository {
    suspend fun upload(uri: Uri, folder: String): Result<String>
}
