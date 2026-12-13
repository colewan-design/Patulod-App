package com.patulod.rider.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.Radii
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.Money
import com.patulod.rider.SentOffer
import com.patulod.core.model.ErrandPhoto
import com.patulod.feature.photos.PhotoStrip
import com.patulod.feature.photos.PhotoViewer
import androidx.compose.runtime.remember

/** How long an errand will take. */
private val ErrandMinutes = listOf(20, 30, 45, 60)

/** How soon the rider can reach a ride's pickup. */
private val RideMinutes = listOf(5, 10, 15, 20)

/**
 * The rider's quote: their own fee or fare, how long, and a note.
 *
 * The customer's budget is shown as a suggestion and pre-fills the field, but
 * the number is the rider's to set (plan §1, voluntary pricing).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferSheet(
    errand: Errand,
    existing: SentOffer?,
    onDismiss: () -> Unit,
    onSend: (fee: Money, minutes: Int, note: String) -> Unit,
    onWithdraw: () -> Unit,
    sending: Boolean = false,
    onReport: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ride = errand.category.isRide
    val feeWord = ErrandCopy.feeWord(errand.category)
    val choices = if (ride) RideMinutes else ErrandMinutes

    val startingFee = (existing?.fee ?: errand.suggestedBudget)?.let { (it.centavos / 100).toString() }.orEmpty()
    var feeText by rememberSaveable(errand.id) { mutableStateOf(startingFee) }
    var minutesIndex by rememberSaveable(errand.id) {
        mutableIntStateOf(choices.indexOf(existing?.minutes).takeIf { it >= 0 } ?: 1)
    }
    var note by rememberSaveable(errand.id) { mutableStateOf(existing?.note.orEmpty()) }
    var viewing by remember { mutableStateOf<ErrandPhoto?>(null) }
    val fee = feeText.toLongOrNull()?.takeIf { it in 1..99_999 }?.let(Money::pesos)
    val from = errand.pickup.address?.let { errand.pickup.label } ?: errand.pickup.area

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(if (existing != null) "Your offer" else "Make an offer", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
            Text(
                text = errand.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = "${errand.category.label} · $from to ${errand.dropoff.area}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            if (errand.referencePhotos.isNotEmpty()) {
                PhotoStrip(
                    errandId = errand.id,
                    photos = errand.referencePhotos,
                    onOpen = { viewing = it },
                    size = 72.dp,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("Your $feeWord", style = MaterialTheme.typography.titleSmall, color = colors.ink)
            PatulodTextField(
                value = feeText,
                onValueChange = { feeText = it.filter(Char::isDigit).take(5) },
                placeholder = "0",
                prefix = "₱",
                numeric = true,
                textStyle = PatulodTextStyles.money,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = errand.suggestedBudget?.let { "The ${if (ride) "passenger" else "customer"} suggested ${it.peso()}. The price is yours to set." }
                    ?: "No ${feeWord} was suggested. Quote what it's worth to you.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
            errand.purchaseBudget?.let {
                Text(
                    text = "The ${it.peso()} purchase is the customer's money, not part of your fee. " +
                        "Agree how it's paid for before you buy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(if (ride) "At the pickup in" else "Done within", style = MaterialTheme.typography.titleSmall, color = colors.ink)
            ChoiceChips(
                options = choices.map { "$it min" },
                selected = minutesIndex,
                onSelect = { minutesIndex = it },
                modifier = Modifier.padding(top = 8.dp),
            )

            PatulodTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                placeholder = "A note for the ${if (ride) "passenger" else "customer"} (optional)",
                singleLine = false,
                minLines = 2,
                modifier = Modifier.padding(top = 18.dp),
            )

            if (ride) {
                Text(
                    text = "Bring a spare helmet for your passenger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = when {
                    sending -> "Sending…"
                    fee == null -> "Enter your $feeWord"
                    existing != null -> "Change offer · ${fee.peso()}"
                    else -> "Send offer · ${fee.peso()}"
                },
                enabled = fee != null && !sending,
                onClick = { fee?.let { onSend(it, choices[minutesIndex], note.trim()) } },
            )
            if (existing != null) {
                TextButton(onClick = onWithdraw, enabled = !sending, modifier = Modifier.fillMaxWidth()) {
                    Text("Withdraw my offer", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
            }
            Text(
                text = "You keep the whole $feeWord. Komyuter takes nothing.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
            ProblemLink(
                text = "Report this ${ErrandCopy.noun(errand.category)} or block the ${if (ride) "passenger" else "customer"}",
                onClick = onReport,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }

    viewing?.let { photo ->
        PhotoViewer(errandId = errand.id, photo = photo, title = "The customer's photo", onDismiss = { viewing = null })
    }
}
