package com.patulod.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.auth.Session
import com.patulod.core.designsystem.BadgeDot
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.designsystem.openNotificationSettings
import com.patulod.core.model.Notice
import com.patulod.core.network.ApiException
import com.patulod.core.network.NoticeApp
import com.patulod.core.network.apiCall
import com.patulod.core.network.toNotice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class NoticesUiState(
    val notices: List<Notice> = emptyList(),
    val loading: Boolean = true,
    val problem: String? = null,
)

/**
 * One app's in-app history. Opening it reads it: once the list is on screen,
 * the API is told everything in it was seen. The list itself still shows
 * which ones were new.
 */
class NoticesViewModel(private val session: Session, private val app: String) : ViewModel() {
    private val _state = MutableStateFlow(NoticesUiState())
    val state: StateFlow<NoticesUiState> = _state.asStateFlow()

    fun load(onSeen: () -> Unit) {
        viewModelScope.launch {
            try {
                val history = apiCall { session.api.notifications(app) }
                _state.update { it.copy(notices = history.notifications.map { n -> n.toNotice() }, loading = false, problem = null) }
                if (history.unread > 0) {
                    apiCall { session.api.readNotifications(NoticeApp(app)) }
                }
                onSeen()
            } catch (e: ApiException) {
                _state.update { it.copy(loading = false, problem = if (it.notices.isEmpty()) e.message else null) }
            }
        }
    }
}

/**
 * The in-app history (plan §5: offers, choices, steps, closings). Works
 * without push. Tapping an entry about an errand opens it, when [onOpenErrand]
 * is given. [app] is "customer" or "rider".
 */
@Composable
fun NoticesScreen(
    session: Session,
    app: String,
    /** Null where the list is a tab of its own, with nothing to go back to. */
    onBack: (() -> Unit)?,
    onSeen: () -> Unit,
    onOpenErrand: ((errandId: String) -> Unit)?,
) {
    val colors = PatulodTheme.colors
    val vm: NoticesViewModel = viewModel(key = "notices-$app") { NoticesViewModel(session, app) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Read again on the way back from the phone's settings.
    var notificationsOn by remember { mutableStateOf(true) }
    LifecycleResumeEffect(vm) {
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        vm.load(onSeen)
        onPauseOrDispose { }
    }
    val now = LocalDateTime.now()

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("Notifications") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!notificationsOn) {
                item(key = "off") {
                    MistCard(Modifier.fillMaxWidth()) {
                        Text("Notifications are off on this phone", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        Text(
                            text = if (app == "rider") {
                                "You won't hear that a customer chose you unless the app is open."
                            } else {
                                "You won't hear about offers or your rider unless the app is open."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                        )
                        PillButton("Turn on", { context.openNotificationSettings() }, Modifier.padding(top = 10.dp))
                    }
                }
            }
            if (state.notices.isEmpty()) {
                item {
                    Text(
                        text = when {
                            state.loading -> "Loading…"
                            state.problem != null -> state.problem.orEmpty()
                            else -> "Nothing yet. News about your errands shows up here."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }
            items(state.notices, key = { it.id }) { notice ->
                val open = notice.errandId?.let { id -> onOpenErrand?.let { { it(id) } } }
                MistCard(Modifier.animateItem().fillMaxWidth(), onClick = open) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 6.dp, end = 10.dp)) {
                            BadgeDot(visible = !notice.read)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(notice.title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                            if (notice.body.isNotBlank()) {
                                Text(notice.body, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
                            }
                            Text(
                                text = listOfNotNull(notice.code, notice.at.ageLabel(now)).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
