package com.patulod.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.auth.Session
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.dial
import com.patulod.core.model.ErrandSide
import com.patulod.core.model.ReportReason
import com.patulod.core.model.SafetyCopy
import com.patulod.core.network.ApiException
import com.patulod.core.network.NewBlock
import com.patulod.core.network.NewReport
import com.patulod.core.network.apiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Who a report is about, and from which errand. [name] is null for a rider
 * browsing the feed, who doesn't know the customer's. [offerId] names the
 * rider for a customer who hasn't chosen one yet; [matched] is true once
 * someone was chosen, which decides the reasons that make sense; [ended] once
 * the errand is over, which changes what blocking does.
 */
data class ReportTarget(
    val errandId: String,
    val side: ErrandSide,
    val name: String?,
    val matched: Boolean,
    val ended: Boolean = false,
    val offerId: String? = null,
) {
    /** "Jun", or "this customer" when the name isn't known. */
    val who: String get() = name ?: if (side == ErrandSide.Customer) "this rider" else "this customer"

    companion object {
        /** Keeps an open sheet open through a rotation. */
        val Saver: Saver<ReportTarget?, Any> = listSaver(
            save = { it?.run { listOf(errandId, side.name, name, matched, ended, offerId) } ?: emptyList() },
            restore = { saved ->
                if (saved.isEmpty()) {
                    null
                } else {
                    ReportTarget(
                        errandId = saved[0] as String,
                        side = ErrandSide.valueOf(saved[1] as String),
                        name = saved[2] as String?,
                        matched = saved[3] as Boolean,
                        ended = saved[4] as Boolean,
                        offerId = saved[5] as String?,
                    )
                }
            },
        )
    }
}

data class ReportUiState(val sending: Boolean = false, val problem: String? = null)

class ReportViewModel(private val session: Session) : ViewModel() {
    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    fun clearProblem() {
        _state.value = ReportUiState()
    }

    fun report(target: ReportTarget, reason: ReportReason, details: String, block: Boolean, onDone: () -> Unit) = send(onDone) {
        session.api.report(target.errandId.toLong(), NewReport(reason.wire, details.ifBlank { null }, block, target.offerId?.toLong()))
    }

    fun block(target: ReportTarget, onDone: () -> Unit) = send(onDone) {
        session.api.block(target.errandId.toLong(), NewBlock(target.offerId?.toLong()))
    }

    private fun send(onDone: () -> Unit, call: suspend () -> Unit) {
        if (_state.value.sending) return
        _state.value = ReportUiState(sending = true)
        viewModelScope.launch {
            try {
                apiCall { call() }
                _state.value = ReportUiState()
                onDone()
            } catch (e: ApiException) {
                _state.value = ReportUiState(problem = e.fieldErrors.values.firstOrNull() ?: e.message)
            }
        }
    }
}

/**
 * Reporting the other side of an errand, blocking them, or both (plan §9).
 * The reported person isn't told, and the sheet says so: it is what people
 * worry about before they tap Send. [onDone] gets the line to show, and
 * whether the person was blocked, which changes what either side sees.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(
    session: Session,
    target: ReportTarget,
    onDismiss: () -> Unit,
    onDone: (message: String, blocked: Boolean) -> Unit,
) {
    val colors = PatulodTheme.colors
    val context = LocalContext.current
    val vm: ReportViewModel = viewModel(key = "report") { ReportViewModel(session) }
    val state by vm.state.collectAsStateWithLifecycle()
    var chosen by rememberSaveable(target.errandId, target.offerId) { mutableStateOf<String?>(null) }
    var details by rememberSaveable(target.errandId, target.offerId) { mutableStateOf("") }
    var alsoBlock by rememberSaveable(target.errandId, target.offerId) { mutableStateOf(false) }
    val reasons = ReportReason.choicesFor(target.side, target.matched)
    val reason = reasons.firstOrNull { it.wire == chosen }
    val missingDetails = reason?.needsDetails == true && details.isBlank()
    val blockedLine = "${target.who.replaceFirstChar { it.uppercase() }} is blocked. You won't be matched again."
    val dismiss = {
        vm.clearProblem()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text("Report ${target.who}", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
            Text(
                text = "Komyuter looks into every report. ${target.who.replaceFirstChar { it.uppercase() }} isn't told.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            Text(
                text = "In danger? Call ${SafetyCopy.EMERGENCY_NUMBER} first",
                style = MaterialTheme.typography.titleSmall,
                color = colors.danger,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.dangerSoft)
                    .clickable(role = Role.Button, onClickLabel = "Call ${SafetyCopy.EMERGENCY_NUMBER}") { context.dial(SafetyCopy.EMERGENCY_NUMBER) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(14.dp))

            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                reasons.forEach { option ->
                    val selected = option == reason
                    Text(
                        text = option.label(target.side).orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) colors.onAccent else colors.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.accent else colors.mist)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { chosen = option.wire })
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

            PatulodTextField(
                value = details,
                onValueChange = { details = it.take(1000) },
                placeholder = if (reason?.needsDetails == true) "What happened?" else "What happened? (optional)",
                singleLine = false,
                minLines = 2,
                modifier = Modifier.padding(top = 14.dp),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .toggleable(value = alsoBlock, role = Role.Switch, onValueChange = { alsoBlock = it }),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Text("Block ${target.who} too", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                    Text(
                        text = blockExplained(target),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
                // The row takes the tap and speaks for both.
                Switch(
                    checked = alsoBlock,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                        checkedBorderColor = colors.accent,
                    ),
                )
            }

            state.problem?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger, modifier = Modifier.padding(top = 12.dp))
            }

            Text(
                text = SafetyCopy.REPORT_LIMITS,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 14.dp),
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = when {
                    state.sending -> "Sending…"
                    reason == null -> "Choose what went wrong"
                    missingDetails -> "Tell us what happened"
                    else -> "Send report"
                },
                enabled = reason != null && !missingDetails && !state.sending,
                onClick = {
                    reason?.let {
                        val block = alsoBlock
                        vm.report(target, it, details.trim(), block) {
                            onDone(if (block) "Report sent. $blockedLine" else "Report sent. Thank you for telling us.", block)
                        }
                    }
                },
            )
            TextButton(
                onClick = { vm.block(target) { onDone(blockedLine, true) } },
                enabled = !state.sending,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Block without reporting",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** What blocking does from here: the errand they share, if any, still runs to its end. */
private fun blockExplained(target: ReportTarget): String = when {
    target.ended -> "You won't be matched again, and your conversation closes."
    target.matched -> "You won't be matched again. This errand still runs to its end."
    target.side == ErrandSide.Customer -> "Their offer closes, and they stop seeing your errands."
    else -> "You stop seeing their errands."
}
