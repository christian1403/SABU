package com.example.sabu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.sabu.ui.auth.AuthMode
import com.example.sabu.ui.components.LocalNetworkPermissionGate
import com.example.sabu.ui.login.LoginRoute
import com.example.sabu.ui.main.MainScreen
import com.example.sabu.ui.register.RegisterRoute
import com.example.sabu.ui.theme.SABUTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SabuApplication).container

        setContent {
            SABUTheme {
                LocalNetworkPermissionGate()

                val currentUser by container.session.userFlow.collectAsState()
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
                            }
                        },
                    )
                    authMode == AuthMode.Login -> LoginRoute(
                        onLoginSuccess = {},
                        onGoToRegister = { authMode = AuthMode.Register },
                    )
                    else -> RegisterRoute(
                        onRegisterSuccess = {},
                        onGoToLogin = { authMode = AuthMode.Login },
                    )
                }
            }
        }
    }
}
