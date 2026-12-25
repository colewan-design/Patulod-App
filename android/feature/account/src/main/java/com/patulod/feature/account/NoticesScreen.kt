package com.patulod.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
import com.patulod.core.designsystem.EmptyList
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.ListEnd
import com.patulod.core.designsystem.ListTop
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.designsystem.openNotificationSettings
import com.patulod.core.model.Notice
import com.patulod.core.network.ApiException
import com.patulod.core.network.NoticeApp
import com.patulod.core.network.apiCall
import com.patulod.core.network.toNotice
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
            .background(colors.page),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("Notifications") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "top") { ListTop() }
            if (!notificationsOn) {
                item(key = "off") {
                    OutlinedCard(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp),
                    ) {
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
                item(key = "empty") {
                    val waiting = if (state.loading) "Loading…" else state.problem
                    if (waiting != null) {
                        Text(
                            text = waiting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    } else {
                        EmptyList(
                            art = PatulodArt.Parcel,
                            title = "Nothing yet",
                            body = "News about your errands shows up here.",
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
            items(state.notices, key = { it.id }) { notice ->
                val open = notice.errandId?.let { id -> onOpenErrand?.let { { it(id) } } }
                NoticeRow(notice, now, open, Modifier.animateItem())
            }
            item(key = "end") { ListEnd() }
        }
    }
}

/** One entry, with a hairline under it. A new one has its title in bold and a dot. */
@Composable
private fun NoticeRow(notice: Notice, now: LocalDateTime, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open the errand", onClick = onOpen) else Modifier)
            .padding(horizontal = 20.dp),
    ) {
        Row(Modifier.padding(vertical = 14.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (notice.read) null else FontWeight.SemiBold,
                    color = colors.ink,
                )
                if (notice.body.isNotBlank()) {
                    Text(notice.body, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
                Text(
                    text = listOfNotNull(notice.code, notice.at.ageLabel(now)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkTertiary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            BadgeDot(visible = !notice.read, modifier = Modifier.padding(start = 12.dp, top = 6.dp))
        }
        HorizontalDivider(color = colors.line)
    }
}
