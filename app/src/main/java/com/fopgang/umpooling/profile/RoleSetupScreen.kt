package com.fopgang.umpooling.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideAction
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.booking.RidePage
import com.fopgang.umpooling.coordination.TripCard
import com.fopgang.umpooling.coordination.TripSectionTitle
import com.fopgang.umpooling.data.UserProfile
import com.fopgang.umpooling.ui.theme.UMPoolingTheme
import com.fopgang.umpooling.ui.theme.brandInk

/**
 * Required step after the first sign-in (B-01, B-02): choose Passenger, Driver or Both.
 * Driver and Both must add the full vehicle before continuing. It replaces the whole app,
 * so there is no way around it except signing out.
 */
@Composable
fun RoleSetupScreen(
    state: ProfileUiState,
    onEdit: ((ProfileForm) -> ProfileForm) -> Unit,
    onSave: () -> Unit,
    onLogout: () -> Unit,
) {
    // Nothing is preselected: the user must make the choice themselves.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val form = state.form
    val enabled = !state.saving
    val askName = state.profile?.displayName.isNullOrBlank()
    BackHandler(enabled = state.saving) { }

    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Spacer(Modifier.height(40.dp))
            Text(stringResource(R.string.onboarding_title), Modifier.semantics { heading() },
                fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.onboarding_subtitle), color = RideMuted.brandInk, fontSize = 15.sp)
            if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (askName) {
                ProfileText(R.string.onboarding_name, form.displayName, ProfileField.NAME in state.problems, enabled, capitalize = true) {
                    onEdit { f -> f.copy(displayName = it.take(ProfileRules.NAME_MAX)) }
                }
            }
            RoleCards(picked, enabled) { role ->
                picked = role
                onEdit { f -> f.copy(role = role) }
            }

            if (picked != null && ProfileRules.needsVehicle(form.role)) {
                TripCard {
                    TripSectionTitle(stringResource(R.string.onboarding_vehicle_title))
                    Text(stringResource(R.string.onboarding_vehicle_hint), color = RideMuted.brandInk, fontSize = 13.sp)
                    VehicleFields(form, state.problems, enabled, onEdit)
                }
            }

            when {
                state.problems.isNotEmpty() -> Message(R.string.profile_check_fields, error = true)
                state.saveFailed -> Message(R.string.profile_save_failed, error = true)
            }
            RideAction(stringResource(R.string.onboarding_continue), enabled = enabled && picked != null, action = onSave)
            if (picked == null) {
                Text(stringResource(R.string.onboarding_choose_role), Modifier.fillMaxWidth(),
                    color = RideMuted.brandInk, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            TextButton(onLogout, Modifier.align(Alignment.CenterHorizontally), enabled = enabled) {
                Text(stringResource(R.string.logout), color = RideMuted.brandInk)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Preview(name = "Role setup", widthDp = 390, heightDp = 844)
@Composable
private fun RoleSetupPreview() {
    val profile = UserProfile("u1", "student@siswa.um.edu.my", displayName = "Aina", needsRoleSetup = true)
    UMPoolingTheme {
        RoleSetupScreen(ProfileUiState(loading = false, profile = profile, form = profile.toForm()), {}, {}, {})
    }
}
