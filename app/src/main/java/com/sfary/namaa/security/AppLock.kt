package com.sfary.namaa.security

import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.settings.SettingsRepository
import com.sfary.namaa.domain.security.LockoutPolicy
import com.sfary.namaa.domain.security.PinHasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * App lock: locked on cold start when a PIN is set, and again after the app has been in the
 * background longer than the auto-lock delay. Wrong PINs trigger an escalating wait.
 */
class AppLock(private val settings: SettingsRepository, private val time: TimeProvider) {
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked
    private var backgroundAt: Long? = null
    private var failures = 0
    private var blockedUntil = 0L
    /** When the user last authenticated (for re-checks before opening sensitive documents). */
    var lastUnlockAt: Long = 0L
        private set

    suspend fun evaluateOnStart() {
        if (settings.current().pinHash == null) unlock()
    }

    fun onBackground() { backgroundAt = time.nowMillis() }

    suspend fun onForeground() {
        val s = settings.current()
        if (s.pinHash == null) { unlock(); return }
        val since = backgroundAt ?: return
        if (time.nowMillis() - since >= s.autoLockSeconds * 1000L) _locked.value = true
        backgroundAt = null
    }

    fun remainingLockoutMs(): Long = (blockedUntil - time.nowMillis()).coerceAtLeast(0)

    /** Checks the PIN; returns true on success. Ignored while a lockout is running. */
    suspend fun tryPin(pin: String): Boolean {
        if (remainingLockoutMs() > 0) return false
        val hash = settings.current().pinHash ?: return true.also { unlock() }
        return if (PinHasher.verify(pin, hash)) { unlock(); true } else {
            failures++
            blockedUntil = time.nowMillis() + LockoutPolicy.delayMillis(failures)
            false
        }
    }

    /** Unlocks as soon as the typed PIN is right, without counting partial input as a failure. */
    suspend fun tryPinSilently(pin: String): Boolean {
        if (remainingLockoutMs() > 0) return false
        val hash = settings.current().pinHash ?: return false
        return PinHasher.verify(pin, hash).also { if (it) unlock() }
    }

    /** Called after a successful biometric prompt. */
    fun unlockWithBiometric() = unlock()

    private fun unlock() {
        failures = 0; blockedUntil = 0
        lastUnlockAt = time.nowMillis()
        _locked.value = false
    }

    fun lockNow() { _locked.value = true }

    suspend fun setPin(pin: String) {
        require(PinHasher.isValidPin(pin))
        val hash = PinHasher.hash(pin)
        settings.update { it.copy(pinHash = hash, secureScreen = true) }
        unlock()
    }

    suspend fun removePin() {
        settings.update { it.copy(pinHash = null, biometricEnabled = false) }
        unlock()
    }

    /** True when [withinMs] has passed since the last unlock and the user must authenticate again. */
    suspend fun needsRecheck(withinMs: Long = 60_000): Boolean = settings.current().pinHash != null && time.nowMillis() - lastUnlockAt > withinMs
}
