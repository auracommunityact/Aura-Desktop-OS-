package com.example.di

import android.content.Context
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.remote.RemoteApiClientFactory
import com.example.data.repository.DesktopRepositoryImpl
import com.example.data.repository.FirebaseAiAssistantRepository
import com.example.data.repository.FirebaseAuthRepository
import com.example.data.repository.RemoteFileRepositoryImpl
import com.example.data.repository.SessionRepositoryImpl
import com.example.data.repository.SettingsRepositoryImpl
import com.example.domain.repository.AiAssistantRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.DesktopRepository
import com.example.domain.repository.RemoteFileRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.SettingsRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val firebaseAuth: FirebaseAuth by lazy { Firebase.auth }

    // Always resolve the provisioned named database from R.string.firestore_database_id
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    val credentialManager: CredentialManager by lazy {
        CredentialManager.create(appContext)
    }

    private val apiFactory: RemoteApiClientFactory by lazy {
        RemoteApiClientFactory(firebaseAuth)
    }

    val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(firebaseAuth, firestore, credentialManager)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(appContext, firestore, firebaseAuth)
    }

    val sessionRepository: SessionRepository by lazy {
        SessionRepositoryImpl(apiFactory, firestore, firebaseAuth)
    }

    val desktopRepository: DesktopRepository by lazy {
        DesktopRepositoryImpl(apiFactory, sessionRepository)
    }

    val remoteFileRepository: RemoteFileRepository by lazy {
        RemoteFileRepositoryImpl(appContext, apiFactory, firestore, firebaseAuth)
    }

    val aiAssistantRepository: AiAssistantRepository by lazy {
        FirebaseAiAssistantRepository()
    }
}
