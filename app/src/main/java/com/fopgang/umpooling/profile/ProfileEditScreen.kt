package com.fopgang.umpooling.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.fopgang.umpooling.data.UserRole

/** FR1.3: personal details, role and vehicle. Vehicle fields appear for drivers only. */
@Composable
fun ProfileEditScreen(
    state: ProfileUiState,
    back: () -> Unit,
    onEdit: ((ProfileForm) -> ProfileForm) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
) {
    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RideHeader(stringResource(R.string.profile_edit_title), back)
            when {
                state.loading -> CircularProgressIndicator(Modifier.padding(top = 24.dp))
                state.loadFailed -> {
                    Text(stringResource(R.string.profile_load_failed), color = MaterialTheme.colorScheme.error)
                    TextButton(onRetry) { Text(stringResource(R.string.profile_retry)) }
                }
                else -> ProfileFormBody(state, onEdit, onSave)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}


@Composable
private fun ProfileFormBody(state: ProfileUiState, onEdit: ((ProfileForm) -> ProfileForm) -> Unit, onSave: () -> Unit) {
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
    Choices(
        options = listOf(
            UserRole.PASSENGERS to R.string.role_passengers,
            UserRole.DRIVERS to R.string.role_drivers,
            UserRole.BOTH to R.string.role_both,
        ),
        selected = form.role, enabled = enabled,
    ) { role -> onEdit { f -> f.copy(role = role) } }

    if (ProfileRules.needsVehicle(form.role)) {
        SectionLabel(R.string.profile_vehicle_section)
        VehicleFields(form, state.problems, enabled, onEdit)
    }

    when {
        state.problems.isNotEmpty() -> Message(R.string.profile_check_fields, error = true)
        state.saveFailed -> Message(R.string.profile_save_failed, error = true)
        state.saved -> Message(R.string.profile_saved, error = false)
    }
    RideAction(stringResource(R.string.profile_save), enabled = enabled, action = onSave)
}

@Composable
internal fun Message(text: Int, error: Boolean) {
    Text(stringResource(text), color = if (error) MaterialTheme.colorScheme.error else RideMuted, fontWeight = FontWeight.Medium)
}
