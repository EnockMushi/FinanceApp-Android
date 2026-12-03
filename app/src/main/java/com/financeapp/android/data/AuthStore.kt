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

    val question1 = stringPreferencesKey("question_1")
    val answerHash1 = stringPreferencesKey("answer_hash_1")
    val answerSalt1 = stringPreferencesKey("answer_salt_1")

    val question2 = stringPreferencesKey("question_2")
    val answerHash2 = stringPreferencesKey("answer_hash_2")
    val answerSalt2 = stringPreferencesKey("answer_salt_2")

    val recoveryHash = stringPreferencesKey("recovery_hash")
    val recoverySalt = stringPreferencesKey("recovery_salt")
    val recoveryIterations = intPreferencesKey("recovery_iterations")
}

/** Questions offered during signup and in Settings → Recovery. */
val SECURITY_QUESTIONS = listOf(
    "What was the name of your first school?",
    "What was the name of your first pet?",
    "What city were you born in?",
    "What is your mother's maiden name?",
    "What was your favourite childhood food?",
    "What was the first concert you attended?",
)

data class AuthCredentials(
    val hash: String,
    val salt: String,
    val iterations: Int,
)

data class RecoveryInfo(
    val questions: List<String>,
    val hasRecoveryCode: Boolean,
)

/**
 * Local, offline account credentials. The password itself is never stored:
 * only a PBKDF2-HMAC-SHA256 hash and a random salt are kept in DataStore.
 * Security answers are normalised and hashed the same way; the recovery code
 * is random and only its hash is stored.
 */
object PasswordHasher {
    const val ITERATIONS = 150_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val RECOVERY_LENGTH = 12
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val whitespace = Regex("\\s+")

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

    /** Answers are forgiving about case and extra spaces. */
    fun normalizeAnswer(value: String): String =
        value.trim().lowercase().replace(whitespace, " ")

    /** Codes are compared without dashes or spaces and without case. */
    fun normalizeRecoveryCode(value: String): String =
        value.uppercase().filter { it.isLetterOrDigit() }

    fun generateRecoveryCode(): String {
        val random = SecureRandom()
        val raw = buildString(RECOVERY_LENGTH) {
            repeat(RECOVERY_LENGTH) {
                append(RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)])
            }
        }
        return raw.chunked(4).joinToString("-")
    }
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

    val recovery: Flow<RecoveryInfo> = context.authDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences ->
            val firstQuestion = preferences[AuthKeys.question1]
                ?.takeIf {
                    !preferences[AuthKeys.answerHash1].isNullOrBlank() &&
                        !preferences[AuthKeys.answerSalt1].isNullOrBlank()
                }
            val secondQuestion = preferences[AuthKeys.question2]
                ?.takeIf {
                    !preferences[AuthKeys.answerHash2].isNullOrBlank() &&
                        !preferences[AuthKeys.answerSalt2].isNullOrBlank()
                }
            RecoveryInfo(
                questions = listOfNotNull(firstQuestion, secondQuestion),
                hasRecoveryCode = !preferences[AuthKeys.recoveryHash].isNullOrBlank() &&
                    !preferences[AuthKeys.recoverySalt].isNullOrBlank(),
            )
        }

    /** Creates the password and its recovery details in one atomic write. */
    suspend fun createAccount(
        password: String,
        questions: List<String>,
        answers: List<String>,
    ): String = storeRegistration(password, questions, answers)

    /**
     * Adds or updates recovery questions. A fresh recovery code is generated
     * and returned so the caller can show it once.
     */
    suspend fun setRecovery(
        questions: List<String>,
        answers: List<String>,
    ): String = storeRegistration(password = null, questions = questions, answers = answers)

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

    suspend fun resetPasswordWithAnswers(answers: List<String>, newPassword: String): Boolean {
        if (answers.size != 2) return false
        val preferences = context.authDataStore.data.first()
        val hash1 = preferences[AuthKeys.answerHash1] ?: return false
        val salt1 = preferences[AuthKeys.answerSalt1] ?: return false
        val hash2 = preferences[AuthKeys.answerHash2] ?: return false
        val salt2 = preferences[AuthKeys.answerSalt2] ?: return false

        val first = PasswordHasher.derive(
            PasswordHasher.normalizeAnswer(answers[0]),
            PasswordHasher.decode(salt1),
        )
        val second = PasswordHasher.derive(
            PasswordHasher.normalizeAnswer(answers[1]),
            PasswordHasher.decode(salt2),
        )
        val valid = MessageDigest.isEqual(PasswordHasher.decode(hash1), first) and
            MessageDigest.isEqual(PasswordHasher.decode(hash2), second)
        if (!valid) return false

        setPassword(newPassword)
        return true
    }

    suspend fun resetPasswordWithRecoveryCode(code: String, newPassword: String): Boolean {
        val preferences = context.authDataStore.data.first()
        val hash = preferences[AuthKeys.recoveryHash] ?: return false
        val salt = preferences[AuthKeys.recoverySalt] ?: return false
        val iterations = preferences[AuthKeys.recoveryIterations] ?: PasswordHasher.ITERATIONS
        val actual = PasswordHasher.derive(
            PasswordHasher.normalizeRecoveryCode(code),
            PasswordHasher.decode(salt),
            iterations,
        )
        if (!MessageDigest.isEqual(PasswordHasher.decode(hash), actual)) return false

        setPassword(newPassword)
        return true
    }

    suspend fun clearCredentials() {
        context.authDataStore.edit { preferences -> preferences.clear() }
    }

    suspend fun hasPassword(): Boolean = credentials.first() != null

    private suspend fun storeRegistration(
        password: String?,
        questions: List<String>,
        answers: List<String>,
    ): String {
        require(questions.size == 2 && answers.size == 2) {
            "Two security questions are required."
        }

        val passwordPair = password?.let {
            val salt = PasswordHasher.newSalt()
            salt to PasswordHasher.derive(it, salt)
        }
        val question1Salt = PasswordHasher.newSalt()
        val question1Hash = PasswordHasher.derive(
            PasswordHasher.normalizeAnswer(answers[0]),
            question1Salt,
        )
        val question2Salt = PasswordHasher.newSalt()
        val question2Hash = PasswordHasher.derive(
            PasswordHasher.normalizeAnswer(answers[1]),
            question2Salt,
        )
        val code = PasswordHasher.generateRecoveryCode()
        val codeSalt = PasswordHasher.newSalt()
        val codeHash = PasswordHasher.derive(
            PasswordHasher.normalizeRecoveryCode(code),
            codeSalt,
        )

        context.authDataStore.edit { preferences ->
            if (passwordPair != null) {
                preferences[AuthKeys.hash] = PasswordHasher.encode(passwordPair.second)
                preferences[AuthKeys.salt] = PasswordHasher.encode(passwordPair.first)
                preferences[AuthKeys.iterations] = PasswordHasher.ITERATIONS
            }
            preferences[AuthKeys.question1] = questions[0]
            preferences[AuthKeys.answerHash1] = PasswordHasher.encode(question1Hash)
            preferences[AuthKeys.answerSalt1] = PasswordHasher.encode(question1Salt)
            preferences[AuthKeys.question2] = questions[1]
            preferences[AuthKeys.answerHash2] = PasswordHasher.encode(question2Hash)
            preferences[AuthKeys.answerSalt2] = PasswordHasher.encode(question2Salt)
            preferences[AuthKeys.recoveryHash] = PasswordHasher.encode(codeHash)
            preferences[AuthKeys.recoverySalt] = PasswordHasher.encode(codeSalt)
            preferences[AuthKeys.recoveryIterations] = PasswordHasher.ITERATIONS
        }
        return code
    }
}
