package com.pdfmaster.docs.ui.viewer

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.pdfmaster.core.domain.AddressKind
import com.pdfmaster.core.domain.BlockedLink
import com.pdfmaster.core.domain.LinkTarget
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.GlassDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.theme.Space

/** Why a link isn’t followed, for people. */
internal fun BlockedLink.message(): UserMessage = UserMessage(
    "Link not opened",
    when (this) {
        BlockedLink.SCRIPT -> "This link would run a script. PDF Master never runs scripts from documents."
        BlockedLink.APP -> "This link would start another program. PDF Master doesn’t allow that."
        BlockedLink.OTHER_FILE -> "This link leads to another file. Open that file yourself if you have it."
        BlockedLink.FORM -> "This link would send or change the form. PDF Master never sends anything from a document."
        BlockedLink.KIND -> "PDF Master doesn’t support this kind of link."
        BlockedLink.BROKEN -> "The address in this link isn’t valid."
    },
)

internal fun LinkTarget.spoken(): String = when (this) {
    is LinkTarget.Page -> "Open link to page ${index + 1}"
    is LinkTarget.Address -> "Open link to $name"
    is LinkTarget.Blocked -> "Link that can’t be opened"
}

/** Shows where a link leads before anything is opened. */
@Composable
internal fun LinkDialog(a: LinkTarget.Address, onProblem: (UserMessage) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (a.kind) { AddressKind.WEB -> "Open this website?"; AddressKind.MAIL -> "Write an email?"; AddressKind.PHONE -> "Call this number?" }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(Space.m)) {
                Text(a.name, Modifier.testTag("linkname"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (a.kind == AddressKind.WEB) Text(a.uri, style = MaterialTheme.typography.bodySmall)
                if (a.disguised) Notice(if (a.kind == AddressKind.MAIL) "This link also fills in hidden recipients. Check the email before you send it." else "This address looks unusual and may imitate another website. Open it only if you trust the document.", warning = true)
                Text(when (a.kind) { AddressKind.WEB -> "It opens in your browser, outside PDF Master."; AddressKind.MAIL -> "Your email app opens. Nothing is sent by itself."; AddressKind.PHONE -> "Your phone app opens with the number filled in." }, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton({ onDismiss(); open(context, a)?.let(onProblem) }) { Text("Open") } },
        dismissButton = {
            Row {
                TextButton({
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Link", if (a.kind == AddressKind.WEB) a.uri else a.name))
                    onDismiss()
                }) { Text("Copy") }
                TextButton(onDismiss) { Text("Cancel") }
            }
        },
    )
}

private fun open(context: Context, a: LinkTarget.Address): UserMessage? {
    val i = when (a.kind) {
        // Only apps that accept links from outside may answer.
        AddressKind.WEB -> Intent(Intent.ACTION_VIEW, Uri.parse(a.uri)).addCategory(Intent.CATEGORY_BROWSABLE)
        AddressKind.MAIL -> Intent(Intent.ACTION_SENDTO, Uri.parse(a.uri))
        AddressKind.PHONE -> Intent(Intent.ACTION_DIAL, Uri.parse(a.uri))
    }
    return try {
        context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        null
    } catch (_: ActivityNotFoundException) {
        UserMessage("No matching app", "No app on this device can open this link. You can copy it instead.")
    } catch (_: SecurityException) {
        UserMessage("Link not opened", "The other app didn’t accept the link. You can copy it instead.")
    }
}
