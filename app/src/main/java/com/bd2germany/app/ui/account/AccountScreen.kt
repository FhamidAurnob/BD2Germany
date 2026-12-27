package com.bd2germany.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.account.SyncStatus
import com.bd2germany.app.data.auth.User
import com.bd2germany.app.ui.components.PrimaryButton
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.components.SwitchRow
import com.bd2germany.app.ui.components.findActivity
import com.bd2germany.app.ui.programs.InfoCard
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Primary
import kotlinx.coroutines.launch

/** Everything the account page can do. Each action returns what went wrong, or null. */
class AccountActions(
    val syncNow: suspend () -> Unit = {},
    val signOut: suspend () -> String? = { null },
    val setEmails: suspend (Boolean) -> String? = { null },
    val sendVerification: suspend () -> String? = { null },
    val checkVerified: suspend () -> String? = { null },
    val delete: suspend (String?) -> String? = { null },
)

@Composable
fun AccountScreen(onBack: () -> Unit, onSignIn: () -> Unit, onSignedOut: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as BD2GermanyApplication
    val user by app.authRepository.currentUser.collectAsState(initial = null)
    val status by app.accountSync.status.collectAsState()
    var emailsOn by remember { mutableStateOf<Boolean?>(null) }

    val uid = user?.uid
    LaunchedEffect(uid) {
        emailsOn = null
        if (uid != null) {
            if (user?.emailVerified == false) app.authRepository.reload() // it may have been confirmed since signing in
            emailsOn = app.authRepository.reminderEmails(uid)
        }
    }

    AccountContent(
        user = user,
        status = status,
        emailsOn = emailsOn,
        onBack = onBack,
        onSignIn = onSignIn,
        actions = AccountActions(
            syncNow = { app.accountSync.sync(pull = true) },
            signOut = { app.authRepository.signOut().also { if (it == null) onSignedOut() } },
            setEmails = { on -> uid?.let { app.authRepository.setReminderEmails(it, on) }.also { if (it == null) emailsOn = on } },
            sendVerification = app.authRepository::sendVerification,
            checkVerified = app.authRepository::reload,
            delete = { password -> context.findActivity()?.let { app.authRepository.deleteAccount(it, password) } },
        ),
    )
}

@Composable
internal fun AccountContent(user: User?, status: SyncStatus, emailsOn: Boolean?, onBack: () -> Unit, onSignIn: () -> Unit, actions: AccountActions) {
    val online = user?.uid != null
    ScreenScaffold(
        title = "Your account",
        subtitle = when {
            online -> user?.email
            user == null || user.isGuest -> "You're using the app as a guest"
            else -> "${user.name}, only on this phone"
        },
        onBack = onBack,
    ) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (online && user != null) {
                SyncCard(status, actions)
                EmailCard(user, emailsOn, actions)
                PrivacyCard()
                DeleteCard(user, actions)
            } else {
                InfoCard(Icons.Outlined.Sync, "Use your plans on every device") {
                    Text(
                        "Sign in to keep your saved programmes, applications, checklist and reminders in your account. " +
                            "You'll see the same list on the BD2Germany website and on a new phone. What you have saved here is added to it.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("Sign in or register", onClick = onSignIn)
                    Text("Optional. Everything in the app works without an account.", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 10.dp))
                }
                PrivacyCard()
            }
        }
    }
}

@Composable
private fun SyncCard(status: SyncStatus, actions: AccountActions) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    InfoCard(Icons.Outlined.Sync, "Sync") {
        Text(
            when (status) {
                SyncStatus.Idle -> "Changes are sent to your account by themselves."
                SyncStatus.Saving -> "Saving…"
                SyncStatus.Saved -> "Everything is saved to your account."
                SyncStatus.Offline -> "Couldn't reach your account. Your changes are safe on this phone and will be sent when you open the app with internet."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(enabled = !busy, onClick = { scope.launch { busy = true; error = null; actions.syncNow(); busy = false } }) { Text("Sync now") }
            OutlinedButton(enabled = !busy, onClick = { scope.launch { busy = true; error = actions.signOut(); busy = false } }) { Text("Sign out") }
        }
        Problem(error)
        Text("Signing out also removes your saved data from this phone. It stays in your account.", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 10.dp))
    }
}

/** The switch for reminder emails. Only confirmed addresses get any. */
@Composable
private fun EmailCard(user: User, emailsOn: Boolean?, actions: AccountActions) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableStateOf(false) }
    InfoCard(Icons.Outlined.Mail, "Reminder emails") {
        if (!user.emailVerified) {
            Text("Confirm your email address first, using the link we sent you.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(enabled = !busy, onClick = { scope.launch { busy = true; error = actions.checkVerified(); busy = false } }) { Text("I've confirmed it") }
            TextButton(enabled = !busy && !sent, onClick = { scope.launch { busy = true; error = actions.sendVerification(); sent = error == null; busy = false } }) {
                Text(if (sent) "Sent. Check your spam folder too." else "Send the link again")
            }
        } else if (emailsOn == null) {
            Text("Connect to the internet to see or change this setting.", style = MaterialTheme.typography.bodyMedium)
        } else {
            SwitchRow("Email me before my deadlines", emailsOn) { on -> if (!busy) scope.launch { busy = true; error = actions.setEmails(on); busy = false } }
        }
        Problem(error)
        Text(
            "You get an email 30, 14, 7 and 1 days before deadlines where you turned on the bell, and before the dates in My applications and your own reminders. " +
                "It is sent through Gmail to ${user.email}. An email can be late or land in spam, so keep your own note of important dates.",
            style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun PrivacyCard() = InfoCard(Icons.Outlined.Lock, "What an account stores") {
    Text(
        "Your email address, saved programmes, applications, checklist, reminders, German grade and chances profile. Google Firebase stores this data in Frankfurt and handles sign-in, " +
            "for which Google may keep your email address in the United States. Other students can't open it; the person who runs BD2Germany can see it in the database. " +
            "Don't write passport or bank details in your notes.",
        style = MaterialTheme.typography.bodyMedium, color = InkMuted,
    )
}

@Composable
private fun DeleteCard(user: User, actions: AccountActions) {
    val scope = rememberCoroutineScope()
    var asking by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    TextButton(onClick = { asking = true; error = null }) { Text("Delete my account", color = Danger) }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { if (!busy) asking = false },
        title = { Text("Delete your account?") },
        text = {
            Column {
                Text("This erases your account and everything stored in it. It can't be undone. The copy on this phone stays.")
                Spacer(Modifier.height(12.dp))
                if (user.hasPassword) {
                    OutlinedTextField(
                        password, { password = it }, label = { Text("Your password") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("Google will ask you to confirm that it is you.")
                }
                Problem(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && (!user.hasPassword || password.isNotEmpty()),
                onClick = {
                    scope.launch {
                        busy = true
                        error = actions.delete(password.takeIf { user.hasPassword })
                        busy = false
                        if (error == null) asking = false
                    }
                },
            ) { Text(if (busy) "Deleting…" else "Delete", color = Danger) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { asking = false }) { Text("Cancel", color = Primary) } },
    )
}

@Composable
private fun Problem(text: String?) {
    if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = Danger, modifier = Modifier.padding(top = 10.dp))
}
