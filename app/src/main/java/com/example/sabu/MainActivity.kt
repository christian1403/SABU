package com.example.sabu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.sabu.ui.auth.AuthMode
import com.example.sabu.ui.components.LocalNetworkPermissionGate
import com.example.sabu.ui.login.LoginRoute
import com.example.sabu.ui.main.MainScreen
import com.example.sabu.ui.register.RegisterRoute
import com.example.sabu.ui.theme.SABUTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SabuApplication).container

        setContent {
            SABUTheme {
                LocalNetworkPermissionGate()

                // Navigasi sederhana: Masuk ↔ Daftar → MainScreen (Jelajah | Pustaka).
                // Diganti Navigation Compose saat layar detail (pembaca, impor) mulai dibuat.
                var currentUser by remember { mutableStateOf(container.session.user) }
                var authMode by rememberSaveable { mutableStateOf(AuthMode.Login) }
                val scope = rememberCoroutineScope()

                val user = currentUser
                when {
                    user != null -> MainScreen(
                        user = user,
                        onLogout = {
                            scope.launch {
                                container.authRepository.logout()
                                authMode = AuthMode.Login
                                currentUser = null
                            }
                        },
                    )
                    authMode == AuthMode.Login -> LoginRoute(
                        onLoginSuccess = { currentUser = it },
                        onGoToRegister = { authMode = AuthMode.Register },
                    )
                    else -> RegisterRoute(
                        onRegisterSuccess = { currentUser = it },
                        onGoToLogin = { authMode = AuthMode.Login },
                    )
                }
            }
        }
    }
}
