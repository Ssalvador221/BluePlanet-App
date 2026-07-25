package com.blueplanet.app.di

import com.blueplanet.app.auth.data.FirebaseAuthRepositoryImpl
import com.blueplanet.app.auth.domain.AuthRepository
import com.blueplanet.app.user.data.FirestoreUserRepositoryImpl
import com.blueplanet.app.user.domain.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: FirestoreUserRepositoryImpl): UserRepository
}
