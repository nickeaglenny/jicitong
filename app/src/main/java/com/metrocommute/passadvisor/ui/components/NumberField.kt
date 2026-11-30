package com.metrocommute.passadvisor.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

@Composable
fun NumberField(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    label: String,
    modifier: Modifier = Modifier,
    suffix: String? = null,
) {
    var text by rememberSaveable(value) { mutableStateOf(value.toString()) }
    LaunchedEffect(value) {
        if (text.toIntOrNull() != value) text = value.toString()
    }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            if (input.length <= 4 && input.all { it.isDigit() }) {
                text = input
                input.toIntOrNull()?.let { parsed ->
                    if (parsed in range) onValueChange(parsed)
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = {
            Text(
                text = "范围 ${range.first}—${range.last}",
                style = MaterialTheme.typography.bodySmall,
            )
        },
    )
}

@Composable
fun OptionalYuanField(
    value: Int?,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "本月已累计（元）",
) {
    var text by rememberSaveable { mutableStateOf(value?.toString().orEmpty()) }
    LaunchedEffect(value) {
        val expected = value?.toString().orEmpty()
        if (text != expected) text = expected
    }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            if (input.length <= 5 && input.all { it.isDigit() }) {
                text = input
                if (input.isEmpty()) {
                    onValueChange(null)
                } else {
                    input.toIntOrNull()?.let { onValueChange(it.coerceIn(0, 1_000)) }
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text("留空 = 自动估算") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = {
            Text(
                text = "填本月已经刷交通卡的金额；留空则按通勤规律估算。",
                style = MaterialTheme.typography.bodySmall,
            )
        },
    )
}
