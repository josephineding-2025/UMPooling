package com.fopgang.umpooling.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideAction
import com.fopgang.umpooling.booking.RideHeader
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.booking.RidePage
import com.fopgang.umpooling.coordination.TripCard
import com.fopgang.umpooling.data.UserRole
import com.fopgang.umpooling.ui.theme.brandInk

/** True when [form] already holds everything Driver or Both needs (type, plate, model, colour, fuel). */
internal fun ProfileForm.hasCompleteVehicle(): Boolean =
    copy(role = UserRole.DRIVERS).problems().none { it in VEHICLE_FIELDS }

/**
 * Change role, opened from the Profile role badge or Personal details (B-06).
 * Driver or Both without a complete vehicle goes to My vehicle first; the role only changes when
 * the vehicle is saved there. Passenger asks before removing the vehicle.
 */
@Composable
fun ChangeRoleScreen(
    state: ProfileUiState,
    back: () -> Unit,
    onSave: (roleOverride: String) -> Unit,
    navigate: (String) -> Unit,
) {
    val current = state.profile?.usersRole
    var requested by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmPassenger by rememberSaveable { mutableStateOf(false) }
    // Leave once the switch requested here has been saved.
    LaunchedEffect(state.saved, requested) { if (state.saved && requested != null) back() }

    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            RideHeader(stringResource(R.string.change_role_title), back)
            Text(stringResource(R.string.change_role_subtitle), color = RideMuted.brandInk, fontSize = 14.sp)
            if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.loading && state.profile == null) CircularProgressIndicator()
            RoleCards(requested ?: current, enabled = !state.saving && state.profile != null) { role ->
                when {
                    role == current -> Unit
                    role == UserRole.PASSENGERS -> confirmPassenger = true
                    state.form.hasCompleteVehicle() -> { requested = role; onSave(role) }
                    else -> navigate("my_vehicle?role=$role")
                }
            }
            if (state.saveFailed) Message(R.string.profile_save_failed, error = true)
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmPassenger) AlertDialog(
        onDismissRequest = { confirmPassenger = false },
        title = { Text(stringResource(R.string.change_role_passenger_title)) },
        text = { Text(stringResource(R.string.change_role_passenger_body)) },
        confirmButton = {
            TextButton({ confirmPassenger = false; requested = UserRole.PASSENGERS; onSave(UserRole.PASSENGERS) }) {
                Text(stringResource(R.string.change_role_confirm))
            }
        },
        dismissButton = { TextButton({ confirmPassenger = false }) { Text(stringResource(R.string.change_role_keep)) } },
    )
}

/**
 * My vehicle (B-04): type, plate, model, colour and fuel. With [pendingRole] it finishes a switch to
 * Driver or Both, and the role is saved together with the vehicle.
 */
@Composable
fun MyVehicleScreen(
    state: ProfileUiState,
    pendingRole: String?,
    back: () -> Unit,
    onEdit: ((ProfileForm) -> ProfileForm) -> Unit,
    onSave: (roleOverride: String?) -> Unit,
    onSwitched: () -> Unit,
) {
    val switching = pendingRole != null && pendingRole != state.profile?.usersRole
    var submitted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.saved, submitted) { if (state.saved && submitted && switching) onSwitched() }
    val roleName = pendingRole?.let { stringResource(roleLabel(it)) }

    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RideHeader(stringResource(R.string.my_vehicle), back)
            when {
                state.loading && state.profile == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp))
                state.loadFailed -> Text(stringResource(R.string.profile_load_failed), color = MaterialTheme.colorScheme.error)
                else -> {
                    if (switching && roleName != null) TripCard {
                        Text(stringResource(R.string.vehicle_switch_banner, roleName), fontSize = 14.sp)
                    }
                    Text(stringResource(R.string.onboarding_vehicle_hint), color = RideMuted.brandInk, fontSize = 13.sp)
                    VehicleFields(state.form, state.problems, !state.saving, onEdit)
                    when {
                        state.problems.isNotEmpty() -> Message(R.string.profile_check_fields, error = true)
                        state.saveFailed -> Message(R.string.profile_save_failed, error = true)
                        state.saved && !switching -> Message(R.string.profile_saved, error = false)
                    }
                    RideAction(
                        if (switching && roleName != null) stringResource(R.string.vehicle_save_switch, roleName)
                        else stringResource(R.string.vehicle_save),
                        enabled = !state.saving,
                    ) {
                        submitted = true
                        onSave(if (switching) pendingRole else null)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
