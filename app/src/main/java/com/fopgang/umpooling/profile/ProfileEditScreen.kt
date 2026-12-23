package com.fopgang.umpooling.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideAction
import com.fopgang.umpooling.booking.RideHeader
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.booking.RidePage

/** FR1.3 Personal details: name, faculty, area, college and role (B-04). The vehicle lives in My vehicle. */
@Composable
fun ProfileEditScreen(
    state: ProfileUiState,
    back: () -> Unit,
    onEdit: ((ProfileForm) -> ProfileForm) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    navigate: (String) -> Unit,
) {
    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RideHeader(stringResource(R.string.personal_details), back)
            when {
                state.loading -> CircularProgressIndicator(Modifier.padding(top = 24.dp))
                state.loadFailed -> {
                    Text(stringResource(R.string.profile_load_failed), color = MaterialTheme.colorScheme.error)
                    TextButton(onRetry) { Text(stringResource(R.string.profile_retry)) }
                }
                else -> ProfileFormBody(state, onEdit, onSave, navigate)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}


@Composable
private fun ProfileFormBody(
    state: ProfileUiState,
    onEdit: ((ProfileForm) -> ProfileForm) -> Unit,
    onSave: () -> Unit,
    navigate: (String) -> Unit,
) {
    val form = state.form
    val enabled = !state.saving
    fun bad(field: ProfileField) = field in state.problems

    Text(state.profile?.usersEmail.orEmpty(), color = RideMuted, fontSize = 13.sp)

    ProfileText(R.string.profile_name_label, form.displayName, bad(ProfileField.NAME), enabled, capitalize = true) {
        onEdit { f -> f.copy(displayName = it.take(ProfileRules.NAME_MAX)) }
    }
    ProfileText(R.string.profile_faculty, form.faculty, bad(ProfileField.FACULTY), enabled, capitalize = true) {
        onEdit { f -> f.copy(faculty = it.take(ProfileRules.TEXT_MAX)) }
    }
    ProfileText(R.string.profile_area, form.residentialArea, bad(ProfileField.AREA), enabled, capitalize = true) {
        onEdit { f -> f.copy(residentialArea = it.take(ProfileRules.TEXT_MAX)) }
    }
    ProfileText(R.string.profile_college, form.residentialCollege, bad(ProfileField.COLLEGE), enabled, capitalize = true) {
        onEdit { f -> f.copy(residentialCollege = it.take(ProfileRules.TEXT_MAX)) }
    }

    SectionLabel(R.string.profile_role)
    val staff = state.profile?.usersRole == com.fopgang.umpooling.data.UserRole.STAFF_ANALYST
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(if (staff) R.string.role_staff else roleLabel(form.role)), Modifier.weight(1f),
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        // Role changes go through Change role, which asks for the vehicle when needed (B-06).
        if (!staff) TextButton({ navigate("change_role") }, enabled = enabled) { Text(stringResource(R.string.change_role_action)) }
    }

    // An older Driver or Both account may be missing vehicle details, which live in My vehicle.
    val vehicleIncomplete = state.problems.any { it in VEHICLE_FIELDS }
    if (vehicleIncomplete) {
        Message(R.string.profile_vehicle_incomplete, error = true)
        TextButton({ navigate("my_vehicle") }) { Text(stringResource(R.string.my_vehicle)) }
    }

    when {
        state.problems.any { it !in VEHICLE_FIELDS } -> Message(R.string.profile_check_fields, error = true)
        state.saveFailed -> Message(R.string.profile_save_failed, error = true)
        state.saved -> Message(R.string.profile_saved, error = false)
    }
    RideAction(stringResource(R.string.profile_save), enabled = enabled, action = onSave)
}

@Composable
internal fun Message(text: Int, error: Boolean) {
    Text(stringResource(text), color = if (error) MaterialTheme.colorScheme.error else RideMuted, fontWeight = FontWeight.Medium)
}

internal val VEHICLE_FIELDS = setOf(ProfileField.VEHICLE_TYPE, ProfileField.PLATE, ProfileField.MODEL, ProfileField.COLOUR, ProfileField.FUEL)
