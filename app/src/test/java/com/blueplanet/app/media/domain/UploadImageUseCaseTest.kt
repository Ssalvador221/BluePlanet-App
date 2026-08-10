package com.blueplanet.app.media.domain

import android.net.Uri
import com.blueplanet.app.core.Result
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeImageRepository(private val result: Result<String>) : ImageRepository {
    var lastFolder: String? = null

    override suspend fun upload(uri: Uri, folder: String): Result<String> {
        lastFolder = folder
        return result
    }
}

class UploadImageUseCaseTest {

    @Test
    fun `delegates to the repository and returns the download url`() = runTest {
        val repository = FakeImageRepository(Result.Success("https://example.com/img.jpg"))
        val useCase = UploadImageUseCase(repository)

        val result = useCase(mockk<Uri>(relaxed = true), folder = "post_images")

        assertTrue(result is Result.Success)
        assertEquals("https://example.com/img.jpg", (result as Result.Success).data)
        assertEquals("post_images", repository.lastFolder)
    }
}
