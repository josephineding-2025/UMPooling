package com.fopgang.umpooling.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideAccent
import com.fopgang.umpooling.booking.RideInk
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.data.UserRole
import com.fopgang.umpooling.ui.theme.brandInk
import com.fopgang.umpooling.ui.theme.brandSurface

/** Vehicle type, plate, model, colour and fuel. Shared by the first-sign-in step and Personal details. */
@Composable
internal fun VehicleFields(
    form: ProfileForm,
    problems: Set<ProfileField>,
    enabled: Boolean,
    onEdit: ((ProfileForm) -> ProfileForm) -> Unit,
) {
    fun bad(field: ProfileField) = field in problems
    Choices(
        options = listOf("car" to R.string.vehicle_car, "motorcycle" to R.string.vehicle_motorcycle),
        selected = form.vehicleType, enabled = enabled, error = bad(ProfileField.VEHICLE_TYPE),
    ) { type -> onEdit { f -> f.copy(vehicleType = type) } }
    ProfileText(R.string.vehicle_plate, form.vehiclePlate, bad(ProfileField.PLATE), enabled, capitalize = true,
        supporting = if (bad(ProfileField.PLATE)) R.string.vehicle_plate_error else null) {
        onEdit { f -> f.copy(vehiclePlate = it.take(12)) }
    }
    ProfileText(R.string.vehicle_model, form.vehicleModel, bad(ProfileField.MODEL), enabled, capitalize = true) {
        onEdit { f -> f.copy(vehicleModel = it.take(ProfileRules.MODEL_MAX)) }
    }
    ProfileText(R.string.vehicle_colour, form.vehicleColour, bad(ProfileField.COLOUR), enabled, capitalize = true) {
        onEdit { f -> f.copy(vehicleColour = it.take(ProfileRules.COLOUR_MAX)) }
    }
    SectionLabel(R.string.fuel_label)
    Choices(
        options = ProfileRules.fuelCategories(form.vehicleType).map { it to fuelLabel(it) },
        selected = form.fuelCategory, enabled = enabled, error = bad(ProfileField.FUEL),
    ) { fuel -> onEdit { f -> f.copy(fuelCategory = fuel) } }
    // B-43: how many passengers the car takes; a motorcycle always takes one.
    if (form.vehicleType != "motorcycle") {
        SectionLabel(R.string.vehicle_seats)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedButton({ onEdit { f -> f.copy(vehicleSeats = (f.vehicleSeats - 1).coerceAtLeast(1)) } }, Modifier.size(44.dp),
                enabled = enabled && form.vehicleSeats > 1, shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                Text("−", fontSize = 20.sp)
            }
            Text(form.vehicleSeats.toString(), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            OutlinedButton({ onEdit { f -> f.copy(vehicleSeats = (f.vehicleSeats + 1).coerceAtMost(6)) } }, Modifier.size(44.dp),
                enabled = enabled && form.vehicleSeats < 6, shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                Text("+", fontSize = 20.sp)
            }
        }
        Text(stringResource(R.string.vehicle_seats_hint), fontSize = 13.sp, color = RideMuted.brandInk)
    }
}

/** One large, tappable card per commuter role, used where the choice is the main decision. */
@Composable
internal fun RoleCards(selected: String?, enabled: Boolean, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple(UserRole.PASSENGERS, R.string.role_passengers, R.string.onboarding_passenger_hint),
            Triple(UserRole.DRIVERS, R.string.role_drivers, R.string.onboarding_driver_hint),
            Triple(UserRole.BOTH, R.string.role_both, R.string.onboarding_both_hint),
        ).forEach { (role, title, hint) ->
            val chosen = role == selected
            Surface(
                Modifier.fillMaxWidth().selectable(chosen, enabled, Role.RadioButton) { onSelect(role) },
                shape = RoundedCornerShape(22.dp),
                color = if (chosen) Color(0xFFFFE3D8).brandSurface else Color(0xFFFFF4F1).brandSurface,
                border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) RideAccent else RideInk.copy(alpha = .12f)),
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(title), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        Text(stringResource(hint), color = RideMuted.brandInk, fontSize = 13.sp)
                    }
                    if (chosen) Icon(Icons.Filled.CheckCircle, null, Modifier.size(24.dp), tint = RideAccent)
                    else Surface(Modifier.size(22.dp), shape = CircleShape, color = Color.Transparent,
                        border = BorderStroke(1.5.dp, RideInk.copy(alpha = .3f))) {}
                }
            }
        }
    }
}

internal fun fuelLabel(fuel: String): Int = when (fuel) {
    "diesel" -> R.string.fuel_diesel
    "hybrid" -> R.string.fuel_hybrid
    "ev" -> R.string.fuel_ev
    else -> R.string.fuel_petrol
}

@Composable
internal fun SectionLabel(label: Int) {
    Text(stringResource(label), Modifier.padding(top = 8.dp), fontWeight = FontWeight.Bold, fontSize = 15.sp)
}

@Composable
internal fun ProfileText(
    label: Int,
    value: String,
    error: Boolean,
    enabled: Boolean,
    capitalize: Boolean = false,
    supporting: Int? = null,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true, isError = error,
        label = { Text(stringResource(label)) },
        supportingText = supporting?.let { { Text(stringResource(it)) } },
        keyboardOptions = KeyboardOptions(
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Choices(
    options: List<Pair<String, Int>>,
    selected: String,
    enabled: Boolean,
    error: Boolean = false,
    onSelect: (String) -> Unit,
) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val chosen = value == selected
            // The app's colours (dark ink when chosen, outlined white otherwise) instead of Material's default lavender.
            FilterChip(
                selected = chosen, onClick = { onSelect(value) }, enabled = enabled,
                label = { Text(stringResource(label), color = if (error && !chosen) MaterialTheme.colorScheme.error else Color.Unspecified) },
                leadingIcon = if (chosen) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.White.copy(alpha = .7f), labelColor = RideInk.brandInk,
                    selectedContainerColor = RideInk, selectedLabelColor = Color.White, selectedLeadingIconColor = Color.White,
                ),
                border = FilterChipDefaults.filterChipBorder(enabled = enabled, selected = chosen,
                    borderColor = Color(0xFFE6BFB2), selectedBorderColor = RideInk),
            )
        }
    }
}
