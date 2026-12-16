package com.mobilador.ff.presentation.screens.splash

import androidx.lifecycle.ViewModel
import com.mobilador.ff.data.datastore.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val prefs: AppPreferences,
) : ViewModel() {

    suspend fun isFirstRun(): Boolean {
        return !prefs.wizardCompleted.first()
    }
}
