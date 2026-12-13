package com.patulod.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A one-of-several choice as a row of equal chips: "20 min · 30 min · 45 min",
 * "Home · Work". The chosen one turns black; the rest are outlined. Each chip is a radio button to
 * TalkBack.
 */
@Composable
fun ChoiceChips(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PatulodTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { index, option ->
            val chosen = index == selected
            val interaction = remember { MutableInteractionSource() }
            val container by animateColorAsState(if (chosen) colors.accent else colors.surface, PatulodMotion.change(), label = "chip")
            val content by animateColorAsState(if (chosen) colors.onAccent else colors.ink, PatulodMotion.change(), label = "chip text")
            val outline by animateColorAsState(if (chosen) colors.accent else colors.line, PatulodMotion.change(), label = "chip outline")
            Text(
                text = option,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .pressScale(interaction)
                    .clip(RoundedCornerShape(12.dp))
                    .background(container)
                    .border(1.dp, outline, RoundedCornerShape(12.dp))
                    .selectable(
                        selected = chosen,
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = 6.dp, vertical = 12.dp),
            )
        }
    }
}

/**
 * Every text field: white with a hairline border that turns black on focus.
 * [prefix] is for a currency sign; [numeric] brings up the number pad, and
 * [keyboardType] picks any other keyboard (email, phone). An [error] turns
 * the border red and is read out beneath the field.
 */
@Composable
fun PatulodTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    numeric: Boolean = false,
    keyboardType: KeyboardType? = null,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val colors = PatulodTheme.colors
    val keyboard = keyboardType ?: if (numeric) KeyboardType.Number else null
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = textStyle, color = colors.inkTertiary) },
        prefix = prefix?.let { { Text(it, style = textStyle, color = colors.ink) } },
        isError = error != null,
        supportingText = error?.let { { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger) } },
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = if (singleLine) 1 else 4,
        textStyle = textStyle.copy(color = colors.ink),
        keyboardOptions = keyboard?.let { KeyboardOptions(keyboardType = it) } ?: KeyboardOptions.Default,
        shape = RoundedCornerShape(Radii.tile),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.ink,
            unfocusedBorderColor = colors.line,
            errorBorderColor = colors.danger,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            errorContainerColor = colors.surface,
            disabledContainerColor = colors.mist,
            cursorColor = colors.ink,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
