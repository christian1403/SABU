package com.example.sabu.ui.login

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

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val identifierError: String? = null,
    val passwordError: String? = null,
    /** Pesan di kotak merah atas form (mockup 1B), mis. kredensial salah / gagal koneksi. */
    val bannerError: String? = null,
    val isLoading: Boolean = false,
    val loggedInUser: User? = null,
)

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onIdentifierChange(value: String) =
        _uiState.update { it.copy(identifier = value, identifierError = null, bannerError = null) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null, bannerError = null) }

    fun togglePasswordVisibility() =
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return

        val identifierError = AuthValidator.loginIdentifier(state.identifier)
        val passwordError = AuthValidator.loginPassword(state.password)
        if (identifierError != null || passwordError != null) {
            _uiState.update { it.copy(identifierError = identifierError, passwordError = passwordError, bannerError = null) }
            return
        }

        _uiState.update { it.copy(isLoading = true, bannerError = null) }
        viewModelScope.launch {
            when (val result = authRepository.login(state.identifier.trim(), state.password)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, loggedInUser = result.data, password = "")
                }
                is ApiResult.HttpError -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        // Error validasi 422 dari Laravel ditampilkan di bawah field masing-masing.
                        // Server mengirim error field email/username dengan kunci "email".
                        identifierError = result.fieldErrors["email"] ?: result.fieldErrors["username"],
                        passwordError = result.fieldErrors["password"],
                        bannerError = result.message,
                    )
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(isLoading = false, bannerError = result.message)
                }
            }
        }
    }

    /** Dipanggil setelah UI berpindah ke layar berikutnya, supaya event sukses tidak terpicu dua kali. */
    fun onLoginHandled() = _uiState.update { LoginUiState() }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SabuApplication
                LoginViewModel(app.container.authRepository)
            }
        }
    }
}
