package com.lumenchat.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumenchat.app.data.model.UserAccount

/** Sign-in button in the menu, or the signed-in person. */
@Composable
fun AccountDrawerItem(
    account: UserAccount?,
    isSigningIn: Boolean,
    colors: NavigationDrawerItemColors,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        selected = false,
        colors = colors,
        shape = RoundedCornerShape(16.dp),
        onClick = onClick,
        icon = {
            when {
                isSigningIn -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                account != null -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                ) {
                    Text(
                        text = account.title.take(1).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                else -> Icon(Icons.Outlined.AccountCircle, contentDescription = null)
            }
        },
        label = {
            Column {
                Text(
                    text = account?.title ?: "Sign in with Google",
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account?.email ?: "Saves your chats to your account",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@Composable
fun AccountDialog(
    account: UserAccount,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(account.title) },
        text = {
            Text(
                "${account.email}\n\nYour chats are saved to this account. If you sign out, " +
                    "they leave this phone and come back when you sign in again."
            )
        },
        confirmButton = {
            TextButton(onClick = onSignOut) {
                Text("Sign out", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private val UserAccount.title: String
    get() = name.ifBlank { email.substringBefore('@').ifBlank { "Account" } }
