package com.financeapp.android.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "financeapp_auth",
)

private object AuthKeys {
    val hash = stringPreferencesKey("password_hash")
    val salt = stringPreferencesKey("password_salt")
    val iterations = intPreferencesKey("password_iterations")
}

data class AuthCredentials(
    val hash: String,
    val salt: String,
    val iterations: Int,
)

/**
 * Local, offline account credentials. The password itself is never stored:
 * only a PBKDF2-HMAC-SHA256 hash and a random salt are kept in DataStore.
 */
object PasswordHasher {
    const val ITERATIONS = 150_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun derive(password: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)
}

class AuthStore(private val context: Context) {

    val credentials: Flow<AuthCredentials?> = context.authDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences ->
            val hash = preferences[AuthKeys.hash]
            val salt = preferences[AuthKeys.salt]
            if (hash.isNullOrBlank() || salt.isNullOrBlank()) {
                null
            } else {
                AuthCredentials(
                    hash = hash,
                    salt = salt,
                    iterations = preferences[AuthKeys.iterations] ?: PasswordHasher.ITERATIONS,
                )
            }
        }

    suspend fun setPassword(password: String) {
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.derive(password, salt)
        context.authDataStore.edit { preferences ->
            preferences[AuthKeys.hash] = PasswordHasher.encode(hash)
            preferences[AuthKeys.salt] = PasswordHasher.encode(salt)
            preferences[AuthKeys.iterations] = PasswordHasher.ITERATIONS
        }
    }

    suspend fun verify(password: String): Boolean {
        val stored = credentials.first() ?: return false
        val salt = PasswordHasher.decode(stored.salt)
        val expected = PasswordHasher.decode(stored.hash)
        val actual = PasswordHasher.derive(password, salt, stored.iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    suspend fun hasPassword(): Boolean = credentials.first() != null
}
