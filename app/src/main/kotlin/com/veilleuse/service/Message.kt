package com.veilleuse.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * What a notification says, read at the moment the user asks for it. Nobody keeps one for longer than it
 * is on the screen, and it is never logged.
 */
class Message(
    val key: String,
    val app: String,
    val title: String,
    val lines: List<String>,
    private val reply: Notification.Action?,
    private val markAsRead: Notification.Action?,
) {
    val canReply: Boolean get() = reply != null
    val canMarkAsRead: Boolean get() = markAsRead != null

    fun markAsRead(context: Context): Boolean = markAsRead?.actionIntent?.trySend(context, Intent()) ?: false

    fun reply(context: Context, text: String): Boolean {
        val inputs = reply?.remoteInputs ?: return false
        val answers = Bundle()
        inputs.filter { it.allowFreeFormInput }.forEach { answers.putCharSequence(it.resultKey, text) }
        val intent = Intent()
        RemoteInput.addResultsToIntent(inputs, intent, answers)
        return reply.actionIntent.trySend(context, intent)
    }

    private fun PendingIntent.trySend(context: Context, extra: Intent): Boolean = try {
        send(context, 0, extra)
        true
    } catch (e: PendingIntent.CanceledException) {
        Log.w("Veilleuse", "The app has withdrawn this action", e)
        false
    }
}

/** Null if the app doesn't want this notification to show on a lock screen at all. */
internal fun readMessage(context: Context, sbn: StatusBarNotification): Message? {
    val notification = sbn.notification
    if (notification.visibility == Notification.VISIBILITY_SECRET) return null
    val extras = notification.extras ?: Bundle.EMPTY
    fun text(name: String) = extras.getCharSequence(name)?.toString()?.trim().orEmpty()
    // The phone asks for the PIN before some actions. This screen can't, so it doesn't offer them.
    val actions = notification.actions.orEmpty().filter { !it.isAuthenticationRequired && it.actionIntent != null }
    return Message(
        key = sbn.key,
        app = appName(context, sbn.packageName),
        title = text(Notification.EXTRA_CONVERSATION_TITLE).ifEmpty { text(Notification.EXTRA_TITLE) },
        lines = conversation(extras).ifEmpty {
            val text = text(Notification.EXTRA_BIG_TEXT).ifEmpty { text(Notification.EXTRA_TEXT) }
            listOf(text).filter { it.isNotEmpty() }
        },
        // Replying asks for the PIN itself, see ReplyActivity.
        reply = notification.actions.orEmpty().firstOrNull { action ->
            action.actionIntent != null && action.remoteInputs.orEmpty().any { it.allowFreeFormInput }
        },
        markAsRead = actions.firstOrNull { it.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ },
    )
}

/** The last messages of a chat, with the names if there are several people. */
private fun conversation(extras: Bundle): List<String> {
    val bundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java) ?: return emptyList()
    val messages = Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)
    val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
    return messages.takeLast(MAX_LINES).mapNotNull { message ->
        val text = message.text?.toString()?.trim().orEmpty()
        val sender = message.senderPerson?.name?.toString()
        if (text.isEmpty()) null else if (group && sender != null) "$sender: $text" else text
    }
}

internal fun appName(context: Context, packageName: String): String = try {
    val packages = context.packageManager
    packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
} catch (_: android.content.pm.PackageManager.NameNotFoundException) {
    packageName
}

/** The flat icon from the status bar. */
internal fun statusIcon(context: Context, sbn: StatusBarNotification): Drawable? =
    sbn.notification.smallIcon?.loadDrawable(context)?.mutate()

private const val MAX_LINES = 3
