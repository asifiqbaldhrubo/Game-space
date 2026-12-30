package com.dhrubo.sensitivity.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

val Accent = Color(0xFF8B7BFF)
val Soft = Color(0xB3FFFFFF)

@Composable
fun Page(title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    content()
}

@Composable
fun Glass(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().background(Color(0x1AFFFFFF), shape).border(1.dp, Color(0x2EFFFFFF), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
fun Note(text: String) = Text(text, color = Soft, style = MaterialTheme.typography.bodySmall)

@Composable
fun Line(label: String, value: String, source: String? = null) = Row(Modifier.fillMaxWidth()) {
    Column(Modifier.weight(1f)) {
        Text(label)
        if (source != null) Note(source)
    }
    Text(value, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
}

@Composable
fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, pick: (T) -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    options.forEach { FilterChip(selected = it == selected, onClick = { pick(it) }, label = { Text(label(it)) }) }
}

@Composable
fun Number(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), change: (String) -> Unit) = OutlinedTextField(
    value, { change(it.filter(Char::isDigit).take(3)) }, label = { Text(label) }, singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier,
)

@Composable
fun Wide(text: String, enabled: Boolean = true, click: () -> Unit) =
    Button(click, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled) { Text(text) }
