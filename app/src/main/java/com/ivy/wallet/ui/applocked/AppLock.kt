package com.ivy.wallet.ui.applocked

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.ivy.base.legacy.SharedPrefs
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** Time since boot and the number of the boot, which a wait after wrong PINs is measured with. */
class LockClock @Inject constructor(
    @ApplicationContext
    private val context: Context,
) {
    fun now(): Long = SystemClock.elapsedRealtime()

    fun boot(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
}

/**
 * The PIN of the app lock and what belongs to it. Only a salted hash of the PIN is stored, and nothing here
 * goes into a backup or a log.
 */
@Singleton
@Suppress("TooManyFunctions")
class AppLock @Inject constructor(
    private val prefs: SharedPrefs,
    private val clock: LockClock,
) {
    private val requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** "Lock sekarang". */
    val lockRequests = requests.asSharedFlow()

    val isEnabled: Boolean
        get() = prefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false)

    val hasPin: Boolean
        get() = prefs.getString(SharedPrefs.APP_LOCK_PIN, null) != null

    var usesFingerprint: Boolean
        get() = prefs.getBoolean(SharedPrefs.APP_LOCK_BIOMETRIC, true)
        set(value) = prefs.putBoolean(SharedPrefs.APP_LOCK_BIOMETRIC, value)

    var afterSeconds: Int
        get() = prefs.getInt(SharedPrefs.APP_LOCK_AFTER_SECONDS, SharedPrefs.APP_LOCK_AFTER_SECONDS_DEFAULT)
        set(value) = prefs.putInt(SharedPrefs.APP_LOCK_AFTER_SECONDS, value)

    val wrongCount: Int
        get() = prefs.getInt(SharedPrefs.APP_LOCK_WRONG_COUNT, 0)

    fun lockNow() {
        requests.tryEmit(Unit)
    }

    fun enable() {
        prefs.putBoolean(SharedPrefs.APP_LOCK_ENABLED, true)
    }

    /** Off, and the PIN is gone: the next time it is turned on asks for a new one. */
    fun disable() {
        prefs.putBoolean(SharedPrefs.APP_LOCK_ENABLED, false)
        prefs.remove(SharedPrefs.APP_LOCK_PIN)
        clearWrong()
    }

    suspend fun setPin(pin: String) {
        val salt = ByteArray(SaltBytes).also { SecureRandom().nextBytes(it) }
        val hash = hash(pin, salt)
        val encoder = Base64.getEncoder()
        prefs.putString(SharedPrefs.APP_LOCK_PIN, "${encoder.encodeToString(salt)}:${encoder.encodeToString(hash)}")
        clearWrong()
    }

    /** False also while a wait runs (and then the try does not count) or if the stored value is malformed. */
    suspend fun check(pin: String): Boolean {
        val stored = prefs.getString(SharedPrefs.APP_LOCK_PIN, null)
        val decoded = if (stored != null && waitSeconds() == 0) decodeStored(stored) else null
        return if (decoded == null) {
            false
        } else {
            val isRight = MessageDigest.isEqual(decoded.second, hash(pin, decoded.first))
            if (isRight) clearWrong() else countWrong()
            isRight
        }
    }

    private fun decodeStored(stored: String): Pair<ByteArray, ByteArray>? {
        val parts = stored.split(':')
        val decoder = Base64.getDecoder()
        val salt = parts.takeIf { it.size == 2 }
            ?.let { runCatching { decoder.decode(it[0]) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
        val hash = parts.takeIf { it.size == 2 }
            ?.let { runCatching { decoder.decode(it[1]) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
        return if (salt != null && hash != null) salt to hash else null
    }

    fun clearWrong() {
        prefs.remove(SharedPrefs.APP_LOCK_WRONG_COUNT)
        prefs.remove(SharedPrefs.APP_LOCK_WAIT_UNTIL)
        prefs.remove(SharedPrefs.APP_LOCK_BOOT)
    }

    /** The seconds that are left before the next try. After a restart of the phone the wait starts over. */
    fun waitSeconds(): Int {
        val full = waitAfter(wrongCount)
        if (full == 0) return 0
        if (prefs.getInt(SharedPrefs.APP_LOCK_BOOT, -1) != clock.boot()) startWait(full)
        val left = prefs.getLong(SharedPrefs.APP_LOCK_WAIT_UNTIL, 0L) - clock.now()
        return ((left + Second - 1) / Second).toInt().coerceIn(0, full)
    }

    private fun countWrong() {
        val count = wrongCount + 1
        prefs.putInt(SharedPrefs.APP_LOCK_WRONG_COUNT, count)
        val wait = waitAfter(count)
        if (wait > 0) startWait(wait)
    }

    private fun startWait(seconds: Int) {
        prefs.putLong(SharedPrefs.APP_LOCK_WAIT_UNTIL, clock.now() + seconds * Second)
        prefs.putInt(SharedPrefs.APP_LOCK_BOOT, clock.boot())
    }

    /** Every fifth wrong try in a row: 30 s, then twice as long each time, 480 s at most. */
    private fun waitAfter(count: Int): Int {
        if (count == 0 || count % TriesPerWait != 0) return 0
        val doublings = (count / TriesPerWait - 1).coerceAtMost(MaxDoublings)
        return FirstWait shl doublings
    }

    private suspend fun hash(pin: String, salt: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        val spec = PBEKeySpec(pin.toCharArray(), salt, Iterations, HashBits)
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val SaltBytes = 16
        const val HashBits = 256
        const val Iterations = 120_000
        const val TriesPerWait = 5
        const val FirstWait = 30
        const val MaxDoublings = 4
        const val Second = 1000L
    }
}
