package com.example.sabu.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sabu.BuildConfig
import com.example.sabu.data.model.User
import com.example.sabu.ui.auth.AuthFooter
import com.example.sabu.ui.auth.AuthMode
import com.example.sabu.ui.auth.AuthModeSwitcher
import com.example.sabu.ui.auth.AuthSubmitButton
import com.example.sabu.ui.auth.AuthTextField
import com.example.sabu.ui.auth.ErrorBanner
import com.example.sabu.ui.components.SabuBrandHeader
import com.example.sabu.ui.theme.SABUTheme
import kotlinx.coroutines.launch

/** Layar Masuk (mockup 1A default, 1B error validasi, 1D loading). */
@Composable
fun LoginRoute(
    onLoginSuccess: (User) -> Unit,
    onGoToRegister: () -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.loggedInUser) {
        state.loggedInUser?.let {
            onLoginSuccess(it)
            viewModel.onLoginHandled()
        }
    }

    LoginScreen(
        state = state,
        onIdentifierChange = viewModel::onIdentifierChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePassword = viewModel::togglePasswordVisibility,
        onSubmit = viewModel::submit,
        onGoToRegister = onGoToRegister,
    )
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onGoToRegister: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val submit = { focus.clearFocus(); onSubmit() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            SabuBrandHeader()
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Memperbaiki pola pikirmu. Masuk untuk melanjutkan bacaanmu.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AuthModeSwitcher(
                    selected = AuthMode.Login,
                    onSelect = { onGoToRegister() },
                    enabled = !state.isLoading,
                )

                state.bannerError?.let { ErrorBanner(it) }

                AuthTextField(
                    value = state.identifier,
                    onValueChange = onIdentifierChange,
                    label = "Email atau username",
                    placeholder = "nama@email.com",
                    error = state.identifierError,
                    enabled = !state.isLoading,
                    keyboardType = KeyboardType.Email,
                    onImeAction = { focus.moveFocus(FocusDirection.Down) },
                )

                AuthTextField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = "Kata sandi",
                    error = state.passwordError,
                    enabled = !state.isLoading,
                    imeAction = ImeAction.Done,
                    onImeAction = submit,
                    isPassword = true,
                    passwordVisible = state.passwordVisible,
                    onTogglePassword = onTogglePassword,
                )

                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    TextButton(
                        onClick = { scope.launch { snackbar.showSnackbar("Fitur lupa kata sandi segera hadir.") } },
                        enabled = !state.isLoading,
                    ) {
                        Text("Lupa kata sandi?", fontWeight = FontWeight.SemiBold)
                    }
                }

                AuthSubmitButton(text = "Masuk", loading = state.isLoading, onClick = submit)

                if (BuildConfig.USE_DUMMY_AUTH) {
                    Text(
                        text = "Mode dummy · coba demo / sabu1234",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }

            AuthFooter("Belum punya akun?", "Daftar", onGoToRegister, enabled = !state.isLoading)
        }
    }
}

@Preview(name = "1A · Masuk — default", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginDefaultPreview() {
    SABUTheme(darkTheme = false) { LoginScreen(LoginUiState(), {}, {}, {}, {}, {}) }
}

@Preview(name = "1B · Masuk — error", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginErrorPreview() {
    SABUTheme(darkTheme = false) {
        LoginScreen(
            LoginUiState(
                identifier = "christian",
                identifierError = null,
                passwordError = "Kata sandi wajib diisi",
                bannerError = "Email/username atau kata sandi salah.",
            ),
            {}, {}, {}, {}, {},
        )
    }
}

@Preview(name = "1D · Masuk — loading", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginLoadingPreview() {
    SABUTheme(darkTheme = false) {
        LoginScreen(LoginUiState(identifier = "demo@sabu.id", password = "sabu1234", isLoading = true), {}, {}, {}, {}, {})
    }
}
