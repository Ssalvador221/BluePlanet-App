package com.blueplanet.app.user.data

import com.blueplanet.app.core.Result
import com.blueplanet.app.core.model.User
import com.blueplanet.app.user.domain.UserRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirestoreUserRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
) : UserRepository {

    private fun usersCollection() = firestore.collection("users")

    override fun observeUser(uid: String): Flow<User> = callbackFlow {
        val registration = usersCollection().document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(
                    User(
                        uid = uid,
                        name = snapshot.getString("name").orEmpty(),
                        photoUrl = snapshot.getString("photoUrl"),
                    ),
                )
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun createProfile(uid: String, name: String): Result<Unit> = try {
        val data = mapOf(
            "name" to name,
            "photoUrl" to null,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        usersCollection().document(uid).set(data).await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }

    override suspend fun updateProfile(uid: String, name: String, photoUrl: String?): Result<Unit> = try {
        val data = mapOf("name" to name, "photoUrl" to photoUrl)
        usersCollection().document(uid).set(data, SetOptions.merge()).await()
        Result.Success(Unit)
    } catch (e: Exception) {
        Result.Failure(e)
    }
}
