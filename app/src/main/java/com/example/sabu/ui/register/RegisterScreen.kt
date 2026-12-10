package com.example.sabu.ui.register

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sabu.data.model.User
import com.example.sabu.ui.auth.AuthFooter
import com.example.sabu.ui.auth.AuthMode
import com.example.sabu.ui.auth.AuthModeSwitcher
import com.example.sabu.ui.auth.AuthSubmitButton
import com.example.sabu.ui.auth.AuthTextField
import com.example.sabu.ui.auth.ErrorBanner
import com.example.sabu.ui.components.SabuCompactHeader
import com.example.sabu.ui.theme.SABUTheme

/** Layar Daftar (mockup 1C). */
@Composable
fun RegisterRoute(
    onRegisterSuccess: (User) -> Unit,
    onGoToLogin: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.registeredUser) {
        state.registeredUser?.let {
            onRegisterSuccess(it)
            viewModel.onRegisterHandled()
        }
    }

    // Tombol kembali Android → ke layar Masuk.
    BackHandler(enabled = !state.isLoading, onBack = onGoToLogin)

    RegisterScreen(
        state = state,
        onNameChange = viewModel::onNameChange,
        onUsernameChange = viewModel::onUsernameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onPasswordConfirmationChange = viewModel::onPasswordConfirmationChange,
        onTogglePassword = viewModel::togglePasswordVisibility,
        onSubmit = viewModel::submit,
        onGoToLogin = onGoToLogin,
    )
}

@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordConfirmationChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onGoToLogin: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val next = { focus.moveFocus(FocusDirection.Down); Unit }
    val submit = { focus.clearFocus(); onSubmit() }
    val enabled = !state.isLoading

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            SabuCompactHeader()
            Spacer(Modifier.height(14.dp))
            Text("Buat akun baru", fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Pustaka, favorit, dan kategorimu tersimpan di akun ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                AuthModeSwitcher(selected = AuthMode.Register, onSelect = { onGoToLogin() }, enabled = enabled)

                state.bannerError?.let { ErrorBanner(it) }

                AuthTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = "Nama",
                    error = state.nameError,
                    enabled = enabled,
                    onImeAction = next,
                )
                AuthTextField(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    label = "Username (opsional)",
                    placeholder = "mis. christian",
                    error = state.usernameError,
                    helper = "Bisa dipakai untuk masuk selain email.",
                    enabled = enabled,
                    keyboardType = KeyboardType.Ascii,
                    onImeAction = next,
                )
                AuthTextField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    label = "Email",
                    placeholder = "nama@email.com",
                    error = state.emailError,
                    enabled = enabled,
                    keyboardType = KeyboardType.Email,
                    onImeAction = next,
                )
                AuthTextField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = "Kata sandi",
                    error = state.passwordError,
                    helper = "Minimal 8 karakter, gabungan huruf dan angka.",
                    enabled = enabled,
                    onImeAction = next,
                    isPassword = true,
                    passwordVisible = state.passwordVisible,
                    onTogglePassword = onTogglePassword,
                )
                AuthTextField(
                    value = state.passwordConfirmation,
                    onValueChange = onPasswordConfirmationChange,
                    label = "Ulangi kata sandi",
                    placeholder = "Ketik ulang kata sandi",
                    error = state.passwordConfirmationError,
                    enabled = enabled,
                    imeAction = ImeAction.Done,
                    onImeAction = submit,
                    isPassword = true,
                    passwordVisible = state.passwordVisible,
                    onTogglePassword = onTogglePassword,
                )

                AuthSubmitButton(
                    text = "Buat akun",
                    loading = state.isLoading,
                    onClick = submit,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            AuthFooter("Sudah punya akun?", "Masuk", onGoToLogin, enabled = enabled)
        }
    }
}

@Preview(name = "1C · Daftar — default", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RegisterDefaultPreview() {
    SABUTheme(darkTheme = false) {
        RegisterScreen(RegisterUiState(name = "Christian Chandra"), {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "1C · Daftar — error", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RegisterErrorPreview() {
    SABUTheme(darkTheme = false) {
        RegisterScreen(
            RegisterUiState(
                name = "Christian Chandra",
                email = "demo@sabu.id",
                username = "christian",
                usernameError = "Username sudah dipakai.",
                emailError = "Email sudah terdaftar.",
                passwordError = "Kata sandi minimal 8 karakter",
                passwordConfirmationError = "Kata sandi tidak sama",
                bannerError = "Validasi gagal.",
            ),
            {}, {}, {}, {}, {}, {}, {}, {},
        )
    }
}
