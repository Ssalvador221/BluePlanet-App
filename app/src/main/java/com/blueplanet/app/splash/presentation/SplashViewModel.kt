package com.blueplanet.app.splash.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blueplanet.app.auth.domain.ObserveAuthStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
) : ViewModel() {

    val isLoggedIn: StateFlow<Boolean?> = observeAuthStateUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}
