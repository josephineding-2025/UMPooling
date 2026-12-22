package com.fopgang.umpooling.booking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ChipInk = Color(0xFF272322)

/** "Leave now" toggle in the app's colours: dark with a tick when on, white with an outline when off. */
@Composable
internal fun LeaveNowChip(selected: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        color = if (selected) ChipInk else Color.White.copy(alpha = .7f),
        border = if (selected) null else BorderStroke(1.dp, Color(0xFFE6BFB2)),
        modifier = Modifier.semantics { this.selected = selected; role = Role.Switch },
    ) {
        Row(Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selected) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = Color.White)
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else ChipInk)
        }
    }
}
