package com.patulod.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.auth.Session
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.HighlightBlock
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.dial
import com.patulod.core.designsystem.email
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.model.BlockedPerson
import com.patulod.core.model.ErrandSide
import com.patulod.core.model.SafetyCopy
import com.patulod.core.model.Support
import com.patulod.core.network.ApiException
import com.patulod.core.network.apiCall
import com.patulod.core.network.toBlockedPerson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** The black bar and the white sheet every account screen shares. */
@Composable
private fun SheetList(title: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) },
        ) { FrameTitle(title) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/**
 * Staying safe (plan §9): the emergency number first, one tap from the
 * dialler, then what to check before and during an errand, what to do when
 * it goes wrong, and what nobody may ask for. Works offline.
 */
@Composable
fun SafetyScreen(side: ErrandSide, onBack: () -> Unit, say: (String) -> Unit) {
    val context = LocalContext.current
    SheetList("Safety", onBack) {
        item {
            HighlightBlock(
                label = "In danger right now?",
                value = "Call ${SafetyCopy.EMERGENCY_NUMBER}",
                trailing = {
                    CircleIconButton(
                        icon = PatulodIcons.Call,
                        description = "Call ${SafetyCopy.EMERGENCY_NUMBER}",
                        onClick = { if (!context.dial(SafetyCopy.EMERGENCY_NUMBER)) say("No phone app to call with") },
                        style = CircleButtonStyle.Paper,
                    )
                },
            )
        }
        item { TipCard("Before an errand", SafetyCopy.before(side)) }
        item { TipCard("While it's going", SafetyCopy.during(side)) }
        item { TipCard("If something goes wrong", SafetyCopy.ifItGoesWrong(side)) }
        item { TipCard("Not allowed on Komyuter", SafetyCopy.notAllowed) }
        item {
            MistCard(Modifier.fillMaxWidth()) {
                Text("Contact Komyuter", style = MaterialTheme.typography.titleSmall, color = PatulodTheme.colors.ink, modifier = Modifier.semantics { heading() })
                Text(
                    text = "For help with your account or an errand, write to ${Support.EMAIL}. In an emergency, call ${SafetyCopy.EMERGENCY_NUMBER} instead.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PatulodTheme.colors.ink,
                    modifier = Modifier.padding(top = 6.dp),
                )
                TextButton(onClick = { if (!context.email(Support.EMAIL, "Komyuter support")) say("No mail app on this phone. Write to ${Support.EMAIL}.") }) {
                    Text("Write an email", style = MaterialTheme.typography.labelLarge, color = PatulodTheme.colors.ink)
                }
            }
        }
    }
}

/** A heading and its points. Also used where the post form says what isn't allowed. */
@Composable
fun TipCard(title: String, points: List<String>, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    MistCard(modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.ink, modifier = Modifier.semantics { heading() })
        points.forEach { point ->
            Row(Modifier.padding(top = 6.dp)) {
                Text("•", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary, modifier = Modifier.padding(end = 8.dp))
                Text(point, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
            }
        }
    }
}

data class BlocksUiState(
    val people: List<BlockedPerson> = emptyList(),
    val loading: Boolean = true,
    val problem: String? = null,
)

class BlocksViewModel(private val session: Session) : ViewModel() {
    private val _state = MutableStateFlow(BlocksUiState())
    val state: StateFlow<BlocksUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            try {
                val people = apiCall { session.api.blocks() }.map { it.toBlockedPerson() }
                _state.value = BlocksUiState(people, loading = false)
            } catch (e: ApiException) {
                _state.update { it.copy(loading = false, problem = e.message) }
            }
        }
    }

    /** Takes them off the list at once, and puts them back if the API says no. */
    fun unblock(person: BlockedPerson, onDone: (problem: String?) -> Unit) {
        val before = _state.value.people
        _state.update { state -> state.copy(people = state.people.filterNot { it.userId == person.userId }) }
        viewModelScope.launch {
            try {
                apiCall { session.api.unblock(person.userId) }
                onDone(null)
            } catch (e: ApiException) {
                _state.update { it.copy(people = before) }
                onDone(e.message)
            }
        }
    }
}

/** The people someone blocked, and letting them back. [onChanged] runs after an unblock: the feed may change. */
@Composable
fun BlockedPeopleScreen(session: Session, onBack: () -> Unit, say: (String) -> Unit, onChanged: () -> Unit) {
    val colors = PatulodTheme.colors
    val vm: BlocksViewModel = viewModel(key = "blocks") { BlocksViewModel(session) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.load() }
    val now = LocalDateTime.now()

    SheetList("Blocked people", onBack) {
        item {
            Text(
                text = when {
                    state.people.isNotEmpty() -> "You won't be matched with them. They aren't told."
                    state.loading -> "Loading…"
                    state.problem != null -> state.problem.orEmpty()
                    else -> "Nobody. You can block someone from an errand or your conversation with them."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
        }
        items(state.people, key = { it.userId }) { person ->
            MistCard(Modifier.animateItem().fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(person.title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        Text(
                            text = "${person.detail} · ${person.at.ageLabel(now)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    TextButton(
                        onClick = {
                            vm.unblock(person) { problem ->
                                say(problem ?: "${person.title} is unblocked.")
                                if (problem == null) onChanged()
                            }
                        },
                    ) {
                        Text("Unblock", style = MaterialTheme.typography.labelLarge, color = colors.ink)
                    }
                }
            }
        }
    }
}
