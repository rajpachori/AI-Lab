package com.rajpachori.expensemanager.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val mobile: String = "",
    val otp: String = "",
    val mobileError: String? = null,
    val otpError: String? = null,
    val requestingOtp: Boolean = false,
    val verifying: Boolean = false,
    val cooldownSeconds: Int = 0,
    val authenticated: Boolean = false,
    val message: String? = null,
    val messageId: Long = 0,
) {
    val inFlight: Boolean get() = requestingOtp || verifying
}

/**
 * Login state machine. Deliberately has no Android dependencies beyond ViewModel so
 * the flow is testable and the S11 HTTP implementation can replace the simulated
 * delay with real calls without touching the screen.
 *
 * One button drives two steps, matching mockup 1's single "Verify & Continue":
 * tap with an empty OTP sends one, tap with a filled OTP verifies.
 */
class LoginViewModel : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    private var cooldownJob: Job? = null

    fun onMobileChange(value: String) {
        _state.update { it.copy(mobile = sanitizeMobile(value), mobileError = null) }
    }

    fun onOtpChange(value: String) {
        _state.update { it.copy(otp = sanitizeOtp(value), otpError = null) }
    }

    /** Single entry point for the primary button and the IME Done action. */
    fun primaryAction() {
        val current = _state.value
        if (current.inFlight || current.authenticated) return

        val mobileProblem = mobileError(current.mobile)
        if (mobileProblem != null) {
            _state.update { it.copy(mobileError = mobileProblem) }
            return
        }

        if (current.otp.isEmpty()) {
            requestOtp()
            return
        }

        val otpProblem = otpError(current.otp)
        if (otpProblem != null) {
            _state.update { it.copy(otpError = otpProblem) }
            return
        }

        verify()
    }

    fun resend() {
        val current = _state.value
        if (current.inFlight || current.cooldownSeconds > 0) return
        requestOtp()
    }

    private fun requestOtp() {
        _state.update {
            it.copy(
                requestingOtp = true,
                mobileError = null,
                otpError = null,
                message = "Debug build — use $DebugOtp",
                messageId = it.messageId + 1,
            )
        }
        viewModelScope.launch {
            // Simulates the provider round-trip; also makes double taps visible in tests.
            delay(400)
            _state.update { it.copy(requestingOtp = false) }
            startCooldown()
        }
    }

    private fun verify() {
        _state.update { it.copy(verifying = true, otpError = null) }
        viewModelScope.launch {
            delay(500)
            _state.update { current ->
                if (current.otp == DebugOtp) {
                    current.copy(verifying = false, authenticated = true)
                } else {
                    current.copy(
                        verifying = false,
                        otpError = "That code is not correct. Try again.",
                    )
                }
            }
        }
    }

    private fun startCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (remaining in ResendCooldownSeconds downTo 1) {
                _state.update { it.copy(cooldownSeconds = remaining) }
                delay(1_000)
            }
            _state.update { it.copy(cooldownSeconds = 0) }
        }
    }
}
