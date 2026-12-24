package com.fopgang.umpooling.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.ai.ImpactInsight
import com.fopgang.umpooling.ui.theme.LocalBrandPalette
import com.fopgang.umpooling.ui.theme.PoolDesign
import com.fopgang.umpooling.ui.theme.brandInk
import kotlinx.coroutines.launch

/**
 * FR5.2 / FR5.3: asks the impact-insights function for an AI-written explanation on request, and says
 * plainly whether the AI wrote it or the rule-based fallback did. [key] resets it (new week, new user).
 */
@Composable
internal fun AiInsightCard(
    key: Any,
    @StringRes title: Int,
    @StringRes button: Int,
    @StringRes actionLabel: Int,
    load: suspend () -> Result<ImpactInsight>,
    onResult: (ImpactInsight?) -> Unit = {},
    onOpenRide: ((String) -> Unit)? = null,
) {
    var insight by remember(key) { mutableStateOf<ImpactInsight?>(null) }
    var loading by remember(key) { mutableStateOf(false) }
    var failed by remember(key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dark = LocalBrandPalette.current.dark
    val accent = if (dark) MaterialTheme.colorScheme.primary else PoolDesign.Strong
    val onAccent = if (dark) MaterialTheme.colorScheme.onPrimary else Color.White
    fun ask() {
        loading = true
        failed = false
        scope.launch {
            load().onSuccess { insight = it; onResult(it) }.onFailure { failed = true }
            loading = false
        }
    }
    DashboardCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✦", color = accent, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            }
            val shown = insight
            if (shown != null) {
                Text(shown.headline, fontWeight = FontWeight.ExtraBold, color = PoolDesign.Text.brandInk)
                Text(shown.body, style = MaterialTheme.typography.bodyMedium)
                shown.points.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                Text(stringResource(actionLabel), style = MaterialTheme.typography.labelMedium, color = PoolDesign.Secondary.brandInk)
                Text(shown.action, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                val ride = shown.tripOfferId
                if (ride != null && onOpenRide != null) {
                    Button({ onOpenRide(ride) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)) {
                        Text(stringResource(R.string.inbox_see_suggested_ride), fontWeight = FontWeight.Bold)
                    }
                }
                Text(stringResource(if (shown.source == "ai") R.string.ai_source_ai else R.string.ai_source_rules),
                    style = MaterialTheme.typography.bodySmall, color = PoolDesign.Secondary.brandInk)
            }
            if (failed) Text(stringResource(R.string.ai_error), color = MaterialTheme.colorScheme.error)
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (shown == null) Button(::ask, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)) {
                Text(stringResource(button), fontWeight = FontWeight.Bold)
            } else OutlinedButton(::ask, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = CircleShape) {
                Text(stringResource(R.string.ai_again))
            }
        }
    }
}
