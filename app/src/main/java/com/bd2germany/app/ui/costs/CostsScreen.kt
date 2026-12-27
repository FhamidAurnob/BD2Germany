package com.bd2germany.app.ui.costs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.domain.CostCalculator
import com.bd2germany.app.domain.CostCalculator.Change
import com.bd2germany.app.domain.CostCalculator.Plan
import com.bd2germany.app.domain.CostCalculator.formatBdt
import com.bd2germany.app.domain.CostCalculator.formatEur
import com.bd2germany.app.domain.CostCalculator.plain
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.theme.Accent
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Good
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.Navy
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import com.bd2germany.app.ui.web.LocalOpenWeb

/** Full Germany budget in taka and euros; every amount can be changed and is remembered. */
@Composable
fun CostsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BD2GermanyApplication
    var config by remember { mutableStateOf<CostCalculator.Config?>(null) }
    var cityRents by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var plan by remember { mutableStateOf(app.costRepository.loadPlan()) }
    LaunchedEffect(Unit) {
        config = app.costRepository.config()
        cityRents = app.mapRepository.load().cities.mapNotNull { c -> c.rent?.let { c.name to it.toDouble() } }.toMap()
    }

    ScreenScaffold(title = "Germany cost calculator", subtitle = "What you need to have ready, in taka and euros", onBack = onBack) {
        val c = config
        if (c == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Primary) }
        } else {
            CostsContent(c, cityRents, plan) { plan = it; app.costRepository.savePlan(it) }
        }
    }
}

@Composable
internal fun CostsContent(config: CostCalculator.Config, cityRents: Map<String, Double>, plan: Plan, onPlan: (Plan) -> Unit) {
    val summary = CostCalculator.summary(config, plan, plan.city?.let { cityRents[it] })
    val change: (String, (Change) -> Change) -> Unit = { id, edit ->
        onPlan(plan.copy(changes = plan.changes + (id to edit(plan.changes[id] ?: Change()))))
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SummaryCard(config, summary)
            SettingsCard(config, cityRents, plan, onPlan)
            config.groups.forEach { group ->
                CostCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GroupIcon(group.id, 24)
                        Text(group.title, style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    summary.lines.filter { it.item.group == group.id }.forEachIndexed { i, line ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Outline)
                        CostLine(line, summary, plan.changes[line.item.id] ?: Change()) { edit -> change(line.item.id, edit) }
                    }
                }
            }
            Text("${config.note} Amounts last updated ${config.updated}.", style = MaterialTheme.typography.labelMedium, color = InkMuted)
            OutlinedButton(onClick = { onPlan(Plan()) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Reset to suggested amounts", color = Primary)
            }
        }
        // The total stays in view while the student edits the lines above.
        Row(
            Modifier.fillMaxWidth().background(Navy).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Money to have ready", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(formatBdt(summary.bdt(summary.eur)), color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun CostCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun SummaryCard(config: CostCalculator.Config, s: CostCalculator.Summary) = CostCard {
    Text("Money to have ready", style = MaterialTheme.typography.labelLarge, color = InkMuted)
    Text(formatBdt(s.bdt(s.eur)), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
    Text(formatEur(s.eur), style = MaterialTheme.typography.titleMedium, color = InkMuted)
    Spacer(Modifier.height(12.dp))
    val spent = if (s.eur > 0) (s.spentEur / s.eur).toFloat().coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Primary)) {
        Box(Modifier.fillMaxWidth(spent).height(10.dp).background(Accent))
    }
    Spacer(Modifier.height(10.dp))
    SplitRow(Accent, "You spend", s.spentEur, s)
    SplitRow(Primary, "Stays yours (blocked account, rent deposit)", s.yoursEur, s)
    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Outline)
    config.groups.forEach { g ->
        val eur = s.groupEur[g.id] ?: 0.0
        if (eur > 0) {
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                GroupIcon(g.id, 18)
                Text(g.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(formatBdt(s.bdt(eur)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    s.monthly?.let { m ->
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Outline)
        Text("Each month in Germany", style = MaterialTheme.typography.titleMedium)
        Text(
            "The blocked account pays you ${formatEur(m.income)}. After rent (${formatEur(m.rent)}) and student insurance (${formatEur(m.insurance)}), " +
                if (m.left >= 0) "${formatEur(m.left)} is left for food, phone and transport."
                else "you are ${formatEur(-m.left)} short before food. Look for a cheaper room or city.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (m.left >= 0) InkMuted else Danger,
        )
    }
}

@Composable
private fun SplitRow(color: Color, label: String, eur: Double, s: CostCalculator.Summary) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text("${formatBdt(s.bdt(eur))} · ${formatEur(eur)}", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
        }
    }
}

@Composable
private fun SettingsCard(config: CostCalculator.Config, cityRents: Map<String, Double>, plan: Plan, onPlan: (Plan) -> Unit) = CostCard {
    val openWeb = LocalOpenWeb.current
    var menu by remember { mutableStateOf(false) }
    val cityText: (String) -> String = { "$it, ${formatEur(cityRents[it] ?: config.averageRent)} a month" }
    val average = "Average, ${formatEur(config.averageRent)} a month"

    NumberField("Exchange rate: 1 euro in taka", plan.rate ?: plain(config.bdtPerEur), Modifier.fillMaxWidth()) { onPlan(plan.copy(rate = it)) }
    Text(
        "Suggested: ${config.rateSource}. Enter your own bank's rate for a closer result.",
        style = MaterialTheme.typography.labelMedium,
        color = InkMuted,
        modifier = Modifier.padding(top = 4.dp),
    )
    SourceLink("See the rate source") { openWeb(config.rateUrl, "Exchange rate") }
    Text("City (sets the rent)", style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(4.dp))
    Box {
        OutlinedButton(onClick = { menu = true }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text(plan.city?.let(cityText) ?: average, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = InkMuted)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.heightIn(max = 380.dp)) {
            DropdownMenuItem(text = { Text(average) }, onClick = { onPlan(plan.copy(city = null)); menu = false })
            cityRents.keys.forEach { city ->
                DropdownMenuItem(text = { Text(cityText(city)) }, onClick = { onPlan(plan.copy(city = city)); menu = false })
            }
        }
    }
    Text(config.rentSource, style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun CostLine(line: CostCalculator.Line, s: CostCalculator.Summary, change: Change, onChange: ((Change) -> Change) -> Unit) {
    val openWeb = LocalOpenWeb.current
    val item = line.item
    val toggle = { onChange { it.copy(on = !line.on) } }
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = toggle), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = line.on, onCheckedChange = { toggle() }, colors = CheckboxDefaults.colors(checkedColor = Primary))
            Text(item.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                if (line.on) formatBdt(s.bdt(line.eur)) else "not included",
                style = if (line.on) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                color = if (line.on) MaterialTheme.colorScheme.onSurface else InkMuted,
            )
        }
        val extra = item.first?.let { "${formatEur(it)} first, then" } ?: item.base?.let { "${formatEur(it)} once, plus" }
        if (extra != null) Text(extra, style = MaterialTheme.typography.labelMedium, color = InkMuted)
        Row(
            Modifier.fillMaxWidth().alpha(if (line.on) 1f else 0.5f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NumberField(if (item.inTaka) "Taka" else "Euros", change.amount ?: plain(line.amount), Modifier.weight(1f)) { v -> onChange { it.copy(amount = v) } }
            if (item.countLabel != null) {
                NumberField("× ${item.countLabel}", change.count ?: line.count.toString(), Modifier.weight(1.4f)) { v -> onChange { it.copy(count = v) } }
            }
        }
        Spacer(Modifier.height(6.dp))
        val tint = if (item.official) Good else Warn
        Surface(shape = RoundedCornerShape(8.dp), color = tint.copy(alpha = 0.12f)) {
            Text(if (item.official) "Official" else "Estimate", style = MaterialTheme.typography.labelMedium, color = tint, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
        }
        Text(item.note, style = MaterialTheme.typography.bodyMedium, color = InkMuted, modifier = Modifier.padding(top = 4.dp))
        if (item.url != null && item.source != null) {
            SourceLink(item.source + (item.checked?.let { ", checked $it" } ?: "")) { openWeb(item.url, item.source) }
        }
    }
}

@Composable
private fun SourceLink(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, style = MaterialTheme.typography.labelMedium, color = Primary) }
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 9 && v.all { it.isDigit() || it == '.' || it == ',' }) onChange(v) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, unfocusedBorderColor = Outline, cursorColor = Primary),
        modifier = modifier,
    )
}

/** costs.json carries emojis for older app versions; the app now draws its own icons, like the website. */
@Composable
private fun GroupIcon(id: String, size: Int) {
    val icon = when (id) {
        "apply" -> Icons.Outlined.EditNote
        "visa" -> Icons.Outlined.Badge
        "funds" -> Icons.Outlined.AccountBalance
        "insurance" -> Icons.Outlined.HealthAndSafety
        "travel" -> Icons.Outlined.Flight
        "home" -> Icons.Outlined.Home
        "uni" -> Icons.Outlined.School
        else -> Icons.Outlined.AddCircleOutline
    }
    Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(size.dp))
    Spacer(Modifier.width(10.dp))
}
