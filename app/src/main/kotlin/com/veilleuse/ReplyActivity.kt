package com.veilleuse

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veilleuse.core.AppTheme
import com.veilleuse.service.LedNotificationListenerService
import com.veilleuse.service.Message
import com.veilleuse.ui.VeilleuseTheme

/**
 * Answers a message from the dark screen. The phone has to be unlocked first, because otherwise anyone
 * could write in the name of its owner. Until then, this shows nothing.
 */
class ReplyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!keyguard.isKeyguardLocked) {
            show()
            return
        }
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = show()
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            },
        )
    }

    private fun show() {
        // Never above the lock screen again, for example after the power button was pressed.
        setShowWhenLocked(false)
        val message = intent.getStringExtra(KEY)?.let { LedNotificationListenerService.read(it) }
        if (message == null || !message.canReply) {
            finishWith(R.string.reply_gone)
            return
        }
        val theme = (application as VeilleuseApp).settings.settings.value?.theme ?: AppTheme.BLACK
        setContent {
            VeilleuseTheme(theme) {
                Reply(message, onCancel = ::finish) { text ->
                    finishWith(if (message.reply(this, text)) R.string.reply_sent else R.string.reply_gone)
                }
            }
        }
    }

    private fun finishWith(text: Int) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        private const val KEY = "key"

        fun open(context: Context, message: Message) = context.startActivity(
            Intent(context, ReplyActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(KEY, message.key),
        )
    }
}

@Composable
private fun Reply(message: Message, onCancel: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .imePadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        ) {
            Text(message.app, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(message.title, style = MaterialTheme.typography.titleLarge)
            for (line in message.lines) Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
                label = { Text(stringResource(R.string.reply)) },
                maxLines = 5,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Button(onClick = { onSend(text.trim()) }, enabled = text.isNotBlank()) {
                    Text(stringResource(R.string.send))
                }
            }
        }
    }
}
