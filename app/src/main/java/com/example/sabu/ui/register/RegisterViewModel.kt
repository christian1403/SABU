package com.example.sabu.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.sabu.SabuApplication
import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.User
import com.example.sabu.data.repository.AuthRepository
import com.example.sabu.ui.auth.AuthValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val name: String = "",
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val passwordConfirmation: String = "",
    val passwordVisible: Boolean = false,
    val nameError: String? = null,
    val usernameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val passwordConfirmationError: String? = null,
    val bannerError: String? = null,
    val isLoading: Boolean = false,
    val registeredUser: User? = null,
)

class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) =
        _uiState.update { it.copy(name = value, nameError = null, bannerError = null) }

    fun onUsernameChange(value: String) =
        _uiState.update { it.copy(username = value.trim(), usernameError = null, bannerError = null) }

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value, emailError = null, bannerError = null) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null, bannerError = null) }

    fun onPasswordConfirmationChange(value: String) =
        _uiState.update { it.copy(passwordConfirmation = value, passwordConfirmationError = null, bannerError = null) }

    fun togglePasswordVisibility() =
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val s = _uiState.value
        if (s.isLoading) return

        val nameError = AuthValidator.name(s.name)
        val usernameError = AuthValidator.username(s.username)
        val emailError = AuthValidator.email(s.email)
        val passwordError = AuthValidator.newPassword(s.password)
        val confirmError = AuthValidator.passwordConfirmation(s.password, s.passwordConfirmation)
        if (listOf(nameError, usernameError, emailError, passwordError, confirmError).any { it != null }) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    usernameError = usernameError,
                    emailError = emailError,
                    passwordError = passwordError,
                    passwordConfirmationError = confirmError,
                    bannerError = null,
                )
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, bannerError = null) }
        viewModelScope.launch {
            val result = authRepository.register(
                name = s.name.trim(),
                username = s.username.trim().ifEmpty { null },
                email = s.email.trim(),
                password = s.password,
                passwordConfirmation = s.passwordConfirmation,
            )
            when (result) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, registeredUser = result.data, password = "", passwordConfirmation = "")
                }
                is ApiResult.HttpError -> _uiState.update {
                    val fe = result.fieldErrors
                    it.copy(
                        isLoading = false,
                        // Nama field mengikuti aturan validasi Laravel (name, username, email, password, password_confirmation).
                        nameError = fe["name"],
                        usernameError = fe["username"],
                        emailError = fe["email"],
                        passwordError = fe["password"],
                        passwordConfirmationError = fe["password_confirmation"],
                        bannerError = result.message,
                    )
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(isLoading = false, bannerError = result.message)
                }
            }
        }
    }

    /** Dipanggil setelah UI pindah ke beranda, supaya event sukses tidak terpicu dua kali. */
    fun onRegisterHandled() = _uiState.update { RegisterUiState() }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SabuApplication
                RegisterViewModel(app.container.authRepository)
            }
        }
    }
}
