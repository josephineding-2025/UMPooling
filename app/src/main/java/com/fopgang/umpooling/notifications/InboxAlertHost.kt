package com.fopgang.umpooling.notifications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.fopgang.umpooling.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * B-34, B-47: while the app is open, a new inbox row shows at once. Rows that need an answer
 * ([INBOX_DIALOG_KINDS], e.g. "Your driver has arrived") open a pop-up; the rest a short banner
 * at the top. A chat message is not announced while that chat is on screen.
 */
@Composable
fun InboxAlertHost(owner: String, currentPath: String?, navigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val resources = LocalContext.current.resources
    val path by rememberUpdatedState(currentPath)
    val repository = remember(owner) { NotificationRepository(owner) }
    val scope = rememberCoroutineScope()
    var dialog by remember(owner) { mutableStateOf<Map<String, String>?>(null) }
    var banner by remember(owner) { mutableStateOf<Map<String, String>?>(null) }

    LaunchedEffect(owner, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { InboxLive.listen(owner) } }
    LaunchedEffect(owner) {
        InboxLive.inserts.collect { row ->
            val entry = row.entry()
            val chat = entry["booking_id"]?.let { "chat/booking/$it" } ?: entry["trip_id"]?.let { "chat/trip/$it" }
            if (row.kind == "message" && chat != null && chat == path) return@collect
            if (row.kind in INBOX_DIALOG_KINDS) dialog = entry else banner = entry
        }
    }
    LaunchedEffect(banner) { if (banner != null) { delay(6_000); banner = null } }

    fun open(entry: Map<String, String>) {
        scope.launch {
            repository.resolve(entry).onSuccess { route ->
                repository.markRead(setOf(notificationIdentity(entry)))
                navigate(route)
            }
        }
    }

    AnimatedVisibility(banner != null, modifier, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        val entry = banner ?: return@AnimatedVisibility
        val text = inboxText(entry, resources)
        Surface(
            onClick = { banner = null; open(entry) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF272322),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text?.title ?: entry["_title"].orEmpty(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text?.body ?: entry["_body"].orEmpty(), color = Color(0xFFF3DDD5), fontSize = 13.sp, lineHeight = 17.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    dialog?.let { entry ->
        val text = inboxText(entry, resources)
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(text?.title ?: entry["_title"].orEmpty()) },
            text = { Text(text?.body ?: entry["_body"].orEmpty()) },
            confirmButton = { TextButton({ dialog = null; open(entry) }) { Text(text?.action ?: stringResource(R.string.inbox_open)) } },
            dismissButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.inbox_later)) } },
        )
    }
}
