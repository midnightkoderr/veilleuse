package com.veilleuse.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.core.KeywordRule
import com.veilleuse.core.KeywordTarget
import com.veilleuse.core.LedSettings

@Composable
fun RulesScreen(settings: LedSettings, edit: Edit, onBack: () -> Unit) {
    val rules = settings.keywordRules
    // The rule being edited, by position. One past the end means a new rule.
    var editing by remember { mutableStateOf<Int?>(null) }

    Page(R.string.rules, onBack) {
        Note(R.string.rules_explained)
        if (rules.isNotEmpty()) {
            Section {
                rules.forEachIndexed { index, rule ->
                    BasicRow(
                        rule.text,
                        stringResource(rule.target.title),
                        Modifier.clickable { editing = index },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                rule.color?.let { ColorDot(it) }
                                if (index > 0) {
                                    TextButton(
                                        onClick = { edit { it.copy(keywordRules = it.keywordRules.movedUp(index)) } },
                                    ) {
                                        Text(stringResource(R.string.move_up))
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
        Section {
            ActionRow(R.string.add_rule) { editing = rules.size }
        }
    }

    editing?.let { index ->
        val old = rules.getOrNull(index)
        RuleDialog(
            old ?: KeywordRule(""),
            settings,
            onSave = { rule ->
                edit { current ->
                    val all = current.keywordRules
                    val changed = if (old == null) {
                        all + rule
                    } else {
                        all.mapIndexed { i, other -> if (i == index) rule else other }
                    }
                    current.copy(keywordRules = changed)
                }
                editing = null
            },
            onDismiss = { editing = null },
            onDelete = if (old == null) {
                null
            } else {
                {
                    edit { it.copy(keywordRules = it.keywordRules.filterIndexed { i, _ -> i != index }) }
                    editing = null
                }
            },
        )
    }
}

@Composable
private fun RuleDialog(
    rule: KeywordRule,
    settings: LedSettings,
    onSave: (KeywordRule) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var text by remember { mutableStateOf(rule.text) }
    var target by remember { mutableStateOf(rule.target) }
    LookDialog(
        title = stringResource(if (onDelete == null) R.string.add_rule else R.string.edit_rule),
        look = settings.appearance,
        startColor = rule.color,
        startBlink = rule.blink,
        autoColor = settings.defaultColor,
        defaultBlink = settings.blink,
        onSave = { color, blink -> onSave(KeywordRule(text.trim(), target, color, blink)) },
        onDismiss = onDismiss,
        canSave = text.isNotBlank(),
        onDelete = onDelete,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            label = { Text(stringResource(R.string.rule_text)) },
            singleLine = true,
        )
        Chips(KeywordTarget.entries, target, { stringResource(it.title) }) { target = it }
    }
}

private fun List<KeywordRule>.movedUp(index: Int): List<KeywordRule> {
    if (index !in 1..lastIndex) return this
    return toMutableList().apply { add(index - 1, removeAt(index)) }
}

private val KeywordTarget.title: Int
    get() = when (this) {
        KeywordTarget.TITLE -> R.string.target_title
        KeywordTarget.TITLE_OR_TEXT -> R.string.target_title_or_text
    }
