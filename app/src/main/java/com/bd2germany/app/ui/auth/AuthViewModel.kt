package com.bd2germany.app.ui.auth

import android.app.Activity
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.auth.AuthRepository
import com.bd2germany.app.data.auth.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { Login, Register }

data class AuthUiState(
    val mode: AuthMode = AuthMode.Login,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmError: String? = null,
    val generalError: String? = null,
    val notice: String? = null,
    val signedIn: Boolean = false,
) {
    /** 0 = empty, 1 = weak, 2 = fair, 3 = good, 4 = strong */
    val passwordStrength: Int
        get() {
            if (password.isEmpty()) return 0
            var score = 0
            if (password.length >= 8) score++
            if (password.any { it.isDigit() }) score++
            if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
            if (password.any { !it.isLetterOrDigit() } || password.length >= 12) score++
            return score.coerceAtLeast(1)
        }
}

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun setMode(mode: AuthMode) = _state.update {
        it.copy(mode = mode, nameError = null, emailError = null, passwordError = null, confirmError = null, generalError = null, notice = null)
    }

    fun onNameChange(v: String) = _state.update { it.copy(name = v, nameError = null, generalError = null) }
    fun onEmailChange(v: String) = _state.update { it.copy(email = v, emailError = null, generalError = null) }
    fun onPasswordChange(v: String) = _state.update { it.copy(password = v, passwordError = null, generalError = null) }
    fun onConfirmChange(v: String) = _state.update { it.copy(confirmPassword = v, confirmError = null, generalError = null) }
    fun togglePasswordVisible() = _state.update { it.copy(passwordVisible = !it.passwordVisible) }
    fun dismissError() = _state.update { it.copy(generalError = null) }

    fun submit() {
        val s = _state.value
        if (s.isLoading || !validate(s)) return
        _state.update { it.copy(isLoading = true, generalError = null, notice = null) }
        viewModelScope.launch {
            val result = when (s.mode) {
                AuthMode.Login -> repository.login(s.email, s.password)
                AuthMode.Register -> repository.register(s.name, s.email, s.password)
            }
            handle(result)
        }
    }

    fun continueWithGoogle(activity: Activity) {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, generalError = null, notice = null) }
        viewModelScope.launch { handle(repository.loginWithGoogle(activity)) }
    }

    fun forgotPassword() {
        val email = _state.value.email
        if (_state.value.isLoading) return
        if (!isEmail(email)) {
            _state.update { it.copy(emailError = "Type your email here first") }
            return
        }
        _state.update { it.copy(isLoading = true, generalError = null, notice = null) }
        viewModelScope.launch {
            val problem = repository.sendPasswordReset(email)
            _state.update { it.copy(isLoading = false, generalError = problem, notice = if (problem == null) "If that email has an account, a reset link is on its way. Check your spam folder too." else null) }
        }
    }

    fun continueAsGuest() {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch { handle(repository.continueAsGuest()) }
    }

    private fun handle(result: AuthResult) = _state.update {
        when (result) {
            is AuthResult.Success -> it.copy(isLoading = false, signedIn = true)
            is AuthResult.Error -> it.copy(isLoading = false, generalError = result.message)
            AuthResult.Cancelled -> it.copy(isLoading = false)
        }
    }

    private fun validate(s: AuthUiState): Boolean {
        val register = s.mode == AuthMode.Register
        val nameError = if (register && s.name.isBlank()) "Please enter your name" else null
        val emailError = when {
            s.email.isBlank() -> "Please enter your email"
            !isEmail(s.email) -> "This email doesn't look right"
            else -> null
        }
        val passwordError = when {
            s.password.isEmpty() -> "Please enter your password"
            register && s.password.length < 8 -> "Use at least 8 characters"
            else -> null
        }
        val confirmError = if (register && s.confirmPassword != s.password) "Passwords don't match" else null
        _state.update { it.copy(nameError = nameError, emailError = emailError, passwordError = passwordError, confirmError = confirmError) }
        return listOf(nameError, emailError, passwordError, confirmError).all { it == null }
    }

    private fun isEmail(text: String) = Patterns.EMAIL_ADDRESS.matcher(text.trim()).matches()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BD2GermanyApplication
                AuthViewModel(app.authRepository)
            }
        }
    }
}
