package com.financeapp.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.financeapp.android.R
import com.financeapp.android.data.SECURITY_QUESTIONS
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.DropdownField
import com.financeapp.android.ui.theme.Indigo
import com.financeapp.android.ui.theme.Sky

/**
 * First-run registration. This is a local account only: the password protects
 * access to the phone's own FinanceApp data, there is no server involved.
 * Step 1 creates the password, step 2 captures recovery questions.
 */
@Composable
fun AccountSetupScreen(
    initialName: String,
    onCreate: (
        name: String,
        password: String,
        confirm: String,
        questions: List<String>,
        answers: List<String>,
        onResult: (String?) -> Unit,
    ) -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(0) }
    var name by remember { mutableStateOf(initialName) }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var question1 by rememberSaveable { mutableStateOf(SECURITY_QUESTIONS.first()) }
    var question2 by rememberSaveable { mutableStateOf(SECURITY_QUESTIONS.getOrElse(1) { SECURITY_QUESTIONS.first() }) }
    var answer1 by rememberSaveable { mutableStateOf("") }
    var answer2 by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AuthBackground {
        if (step == 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Create your account", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Protect this phone's finance data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Step 1 of 2 · Choose a password for FinanceApp. It stays on this device and is stored only as a securely hashed value.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Your name (optional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(10.dp))
            PasswordField(
                value = password,
                onValueChange = {
                    password = it
                    error = null
                },
                label = "Password",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(10.dp))
            PasswordField(
                value = confirm,
                onValueChange = {
                    confirm = it
                    error = null
                },
                label = "Confirm password",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Done,
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    when {
                        password.length < 4 -> error = "Use at least 4 characters."
                        password != confirm -> error = "The passwords do not match."
                        else -> {
                            error = null
                            step = 1
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
            ) { Text("Continue") }
            Spacer(Modifier.height(10.dp))
            Text(
                "There is no password reset without recovery questions. You set those up next.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Set up recovery", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Step 2 of 2 · Used only on this phone",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Choose two questions and answer them. If you forget your password, the answers let you set a new one without losing your data. Answers are stored only as salted hashes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            DropdownField(
                label = "Question 1",
                value = question1,
                options = SECURITY_QUESTIONS,
                optionLabel = { it },
                onSelect = {
                    question1 = it
                    error = null
                },
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = answer1,
                onValueChange = {
                    answer1 = it
                    error = null
                },
                label = { Text("Answer 1") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(12.dp))
            DropdownField(
                label = "Question 2",
                value = question2,
                options = SECURITY_QUESTIONS,
                optionLabel = { it },
                onSelect = {
                    question2 = it
                    error = null
                },
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = answer2,
                onValueChange = {
                    answer2 = it
                    error = null
                },
                label = { Text("Answer 2") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (question1 == question2) {
                        error = "Choose two different questions."
                    } else if (answer1.trim().length < 2 || answer2.trim().length < 2) {
                        error = "Answer both security questions."
                    } else {
                        busy = true
                        onCreate(
                            name,
                            password,
                            confirm,
                            listOf(question1, question2),
                            listOf(answer1, answer2),
                        ) { problem ->
                            busy = false
                            error = problem
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                enabled = !busy,
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Create account")
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { step = 0 }, enabled = !busy) { Text("Back to password") }
        }
    }
}

/** Shows the one-time recovery code after signup. */
@Composable
fun RecoveryCodeScreen(code: String, onDone: () -> Unit) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    BackHandler(onBack = onDone)

    AuthBackground {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Save your recovery code", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Shown once · keep it offline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "If you ever forget your password, this code lets you set a new one. Write it down or copy it somewhere safe now.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        RecoveryCodeCard(code)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("FinanceApp recovery code", code))
                copied = true
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) { Text(if (copied) "Copied to clipboard" else "Copy code") }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
        ) { Text("I've saved it — continue") }
        Spacer(Modifier.height(10.dp))
        Text(
            "You can create a new recovery code later in Settings → Recovery. Creating a new one replaces this code.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Login gate shown on every cold start and after a minute in the background. */
@Composable
fun UnlockScreen(
    displayName: String,
    onUnlock: (password: String, onResult: (Boolean) -> Unit) -> Unit,
    onForgotPassword: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AuthBackground {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    if (displayName.isBlank()) "Welcome back" else "Welcome back, $displayName",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Enter your password to unlock",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        PasswordField(
            value = password,
            onValueChange = {
                password = it
                error = null
            },
            label = "Password",
            visible = visible,
            onToggleVisible = { visible = !visible },
            imeAction = ImeAction.Done,
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                error.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (password.isEmpty()) {
                    error = "Enter your password."
                } else {
                    busy = true
                    onUnlock(password) { ok ->
                        busy = false
                        if (ok) {
                            password = ""
                        } else {
                            password = ""
                            error = "Wrong password. Try again."
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
            enabled = !busy,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text("Unlock")
        }
        TextButton(onClick = onForgotPassword, enabled = !busy) { Text("Forgot password?") }
        Text(
            "Your transactions are stored only on this phone. The app locks automatically after a minute in the background.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Offline password reset. Recovery questions or the one-time recovery code can
 * be used; if neither works, the only remaining option is erasing local data.
 */
@Composable
fun ForgotPasswordScreen(
    questions: List<String>,
    hasRecoveryCode: Boolean,
    onResetWithAnswers: (
        answers: List<String>,
        newPassword: String,
        confirm: String,
        onResult: (String?) -> Unit,
    ) -> Unit,
    onResetWithCode: (
        code: String,
        newPassword: String,
        confirm: String,
        onResult: (String?) -> Unit,
    ) -> Unit,
    onEraseEverything: (onDone: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    val canUseQuestions = questions.size == 2
    val canUseCode = hasRecoveryCode
    var mode by remember(canUseQuestions, canUseCode) {
        mutableStateOf(
            when {
                canUseQuestions -> "questions"
                canUseCode -> "code"
                else -> "none"
            },
        )
    }
    var answer1 by remember { mutableStateOf("") }
    var answer2 by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmErase by remember { mutableStateOf(false) }

    AuthBackground {
        TextButton(
            onClick = onBack,
            enabled = !busy,
            contentPadding = PaddingValues(horizontal = 4.dp),
            modifier = Modifier.align(Alignment.Start),
        ) { Text("← Back") }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Reset your password", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Prove it's you without a server",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        if (mode == "none") {
            Text(
                "No recovery was set up for this account, so there is no way to verify you offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (canUseQuestions && canUseCode) {
                ChoiceChips(
                    options = listOf(
                        "questions" to "Security questions",
                        "code" to "Recovery code",
                    ),
                    selected = mode,
                    onSelect = {
                        mode = it
                        error = null
                    },
                )
                Spacer(Modifier.height(14.dp))
            }

            if (mode == "questions") {
                Text(questions[0], style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = answer1,
                    onValueChange = {
                        answer1 = it
                        error = null
                    },
                    label = { Text("Your answer") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(questions[1], style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = answer2,
                    onValueChange = {
                        answer2 = it
                        error = null
                    },
                    label = { Text("Your answer") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        error = null
                    },
                    label = { Text("Recovery code") },
                    placeholder = { Text("ABCD-EFGH-JKLM") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
            }

            Spacer(Modifier.height(16.dp))
            PasswordField(
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    error = null
                },
                label = "New password",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(10.dp))
            PasswordField(
                value = confirm,
                onValueChange = {
                    confirm = it
                    error = null
                },
                label = "Confirm new password",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Done,
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    when {
                        mode == "questions" && (answer1.isBlank() || answer2.isBlank()) ->
                            error = "Answer both security questions."
                        mode == "code" && code.isBlank() ->
                            error = "Enter your recovery code."
                        newPassword.length < 4 ->
                            error = "Use at least 4 characters."
                        newPassword != confirm ->
                            error = "The new passwords do not match."
                        else -> {
                            busy = true
                            val callback: (String?) -> Unit = { problem ->
                                busy = false
                                error = problem
                            }
                            if (mode == "questions") {
                                onResetWithAnswers(listOf(answer1, answer2), newPassword, confirm, callback)
                            } else {
                                onResetWithCode(code, newPassword, confirm, callback)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                enabled = !busy,
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Reset password")
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { confirmErase = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            enabled = !busy,
        ) {
            Text("Erase all data and start over", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Erasing removes every transaction, setting and the account itself. JSON backups are not affected.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    if (confirmErase) {
        EraseDataDialog(
            onConfirm = {
                busy = true
                onEraseEverything { busy = false }
            },
            onDismiss = { confirmErase = false },
        )
    }
}

@Composable
private fun EraseDataDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val canErase = text.trim().equals("ERASE", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Erase all local data?") },
        text = {
            Column {
                Text(
                    "This deletes every transaction, budget, debt, schedule and the account itself. It cannot be undone, and JSON backups are not affected.",
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Type ERASE to confirm") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                enabled = canErase,
            ) {
                Text("Erase", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun RecoveryCodeCard(code: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            code,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            fontFamily = FontFamily.Monospace,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AuthBackground(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Indigo, Color(0xFF312E81), Sky))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.financeapp_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "FinanceApp",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    content()
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "by Enock Mushi",
                color = Color.White.copy(alpha = 0.92f),
                fontFamily = FontFamily.Cursive,
                fontSize = 20.sp,
            )
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    imeAction: ImeAction,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
        ),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password",
                )
            }
        },
    )
}
