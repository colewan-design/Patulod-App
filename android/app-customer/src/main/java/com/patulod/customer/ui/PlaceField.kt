package com.patulod.customer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.maps.FoundPlace
import com.patulod.core.maps.PlaceSearch
import com.patulod.core.maps.PlaceSuggestion
import com.patulod.core.model.BoundingBox
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Letters typed before the first search, and the pause after the last key. */
private const val MIN_QUERY = 3
private const val TYPING_PAUSE_MS = 300L

/**
 * A text field that offers matching places and addresses in a list under it
 * as the person types, from Mapbox, kept to the areas Komyuter serves.
 * Picking one hands back the place with its map pin ([onPick]).
 *
 * Without a Mapbox token in the build ([search] null), or offline, it is a
 * plain text field and whatever is typed is kept.
 */
@Composable
fun PlaceField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    search: PlaceSearch?,
    within: BoundingBox?,
    session: () -> String,
    onPick: (FoundPlace) -> Unit,
    onPickFailed: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    val colors = PatulodTheme.colors
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    // Only what the person typed is searched, not text a pick filled in.
    var typed by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf(emptyList<PlaceSuggestion>()) }
    var picking by remember { mutableStateOf(false) }

    LaunchedEffect(value, focused, typed, search) {
        val query = value.trim()
        if (search == null || !focused || !typed || query.length < MIN_QUERY) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(TYPING_PAUSE_MS)
        suggestions = search.suggest(query, session(), within)
    }

    Column(modifier) {
        PatulodTextField(
            value = value,
            onValueChange = {
                typed = true
                onValueChange(it)
            },
            placeholder = placeholder,
            error = error,
            modifier = Modifier.onFocusChanged { focused = it.isFocused },
        )
        if (suggestions.isNotEmpty() && search != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                Column {
                    suggestions.forEachIndexed { index, suggestion ->
                        if (index > 0) HorizontalDivider(color = colors.line)
                        SuggestionRow(
                            suggestion = suggestion,
                            enabled = !picking,
                            onClick = {
                                scope.launch {
                                    picking = true
                                    val place = search.retrieve(suggestion, session())
                                    picking = false
                                    if (place == null) {
                                        onPickFailed()
                                        return@launch
                                    }
                                    typed = false
                                    suggestions = emptyList()
                                    onPick(place)
                                    focus.clearFocus()
                                }
                            },
                        )
                    }
                    // Mapbox asks for attribution wherever its search results are shown.
                    Text(
                        text = "Search by Mapbox",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkTertiary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(suggestion: PlaceSuggestion, enabled: Boolean, onClick: () -> Unit) {
    val colors = PatulodTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Use this place", onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = if (suggestion.isPlace) Icons.Filled.Storefront else Icons.Filled.Place,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.padding(start = 12.dp)) {
            Text(
                text = suggestion.name,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            suggestion.detail?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
