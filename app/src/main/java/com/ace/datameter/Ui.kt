package com.ace.datameter

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DCard(modifier: Modifier = Modifier, accent: Color = C.Border, content: @Composable ColumnScope.() -> Unit) {
    val bracket = C.Gold.copy(alpha = if (C.light) 0.6f else 0.55f)
    Column(
        modifier.fillMaxWidth().drawBehind {
            val len = 13.dp.toPx()
            val sw = 2.dp.toPx()
            val w = size.width
            val h = size.height
            drawLine(bracket, Offset(0f, len), Offset(0f, 0f), strokeWidth = sw)
            drawLine(bracket, Offset(0f, 0f), Offset(len, 0f), strokeWidth = sw)
            drawLine(bracket, Offset(w - len, 0f), Offset(w, 0f), strokeWidth = sw)
            drawLine(bracket, Offset(w, 0f), Offset(w, len), strokeWidth = sw)
            drawLine(bracket, Offset(0f, h - len), Offset(0f, h), strokeWidth = sw)
            drawLine(bracket, Offset(0f, h), Offset(len, h), strokeWidth = sw)
            drawLine(bracket, Offset(w - len, h), Offset(w, h), strokeWidth = sw)
            drawLine(bracket, Offset(w, h), Offset(w, h - len), strokeWidth = sw)
        }.background(C.Card, RoundedCornerShape(18.dp))
            .border(1.dp, accent, RoundedCornerShape(18.dp)).padding(14.dp),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, right: String = "") {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
        if (right.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Text(right, color = C.Muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun PButton(text: String, bg: Color = C.Emerald, fg: Color = C.Ink, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(bg).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.5.sp)
    }
}

@Composable
fun PGhostButton(text: String, fg: Color = C.Text, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(C.Card2)
            .border(1.dp, C.Border, RoundedCornerShape(14.dp)).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun PChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(end = 8.dp).clip(RoundedCornerShape(20.dp))
            .background(if (selected) C.Emerald else C.Card2)
            .border(1.dp, if (selected) C.Mint else C.Border, RoundedCornerShape(20.dp))
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = if (selected) C.Ink else C.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
    }
}

@Composable
fun SegTabs(mode: Int, onMode: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        PChip("MOBILE", mode == 0) { onMode(0) }
        PChip("WI-FI", mode == 1) { onMode(1) }
        PChip("BOTH", mode == 2) { onMode(2) }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(text, color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
fun PField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, numeric: Boolean = false) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(C.Mint),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().background(C.Bg2, RoundedCornerShape(12.dp))
                    .border(1.dp, C.Border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (value.isEmpty()) Text(placeholder, color = C.Dim, fontSize = 15.sp)
                inner()
            }
        }
    )
}

@Composable
fun RingGauge(pct: Float, title: String, big: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    val animPct by animateFloatAsState(targetValue = pct.coerceIn(0f, 1f), animationSpec = tween(650), label = "ring")
    Box(modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            val stroke = 16.dp.toPx()
            val d = minOf(size.width, size.height) - stroke
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val sz = Size(d, d)
            drawArc(color = C.Border, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = stroke, cap = StrokeCap.Round))
            val sweep = 360f * animPct
            if (sweep > 0.5f) {
                drawArc(color = color.copy(alpha = 0.22f), startAngle = -90f, sweepAngle = sweep, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = stroke + 10.dp.toPx(), cap = StrokeCap.Round))
                drawArc(color = color, startAngle = -90f, sweepAngle = sweep, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = stroke, cap = StrokeCap.Round))
                val ang = Math.toRadians((-90f + sweep).toDouble())
                val r = d / 2f
                val cx = size.width / 2f + (r * Math.cos(ang)).toFloat()
                val cy = size.height / 2f + (r * Math.sin(ang)).toFloat()
                drawCircle(color = C.Text, radius = stroke * 0.28f, center = Offset(cx, cy))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(2.dp))
            Text(big, color = C.Text, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 38.sp)
            Text(sub, color = C.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun StatBox(label: String, value: String, sub: String = "", accent: Color = C.Mint, modifier: Modifier = Modifier) {
    Column(modifier.background(C.Bg2, RoundedCornerShape(14.dp)).border(1.dp, C.Border, RoundedCornerShape(14.dp)).padding(10.dp)) {
        Text(label, color = C.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(value, color = accent, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = C.Serif)
        if (sub.isNotEmpty()) Text(sub, color = C.Dim, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AlertPill(text: String, hit: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (hit) C.Danger.copy(alpha = 0.18f) else C.Bg2)
            .border(1.dp, if (hit) C.Danger else C.Border, RoundedCornerShape(12.dp))
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (hit) C.Danger else C.Dim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BarRow(name: String, right: String, frac: Float, color: Color, sub: String = "", onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(color.copy(alpha = 0.22f))
                    .border(1.dp, color.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(name.take(1).uppercase(), color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, color = C.Dim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(right, color = C.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(C.Bg2)) {
            if (frac > 0f) {
                Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(7.dp).clip(RoundedCornerShape(4.dp)).background(color))
            }
        }
    }
}

@Composable
fun PToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier.width(52.dp).height(30.dp).clip(RoundedCornerShape(15.dp))
            .background(if (checked) C.Emerald else C.Card2)
            .border(1.dp, if (checked) C.Mint else C.Border, RoundedCornerShape(15.dp))
            .clickable { onChange(!checked) }.padding(3.dp)
    ) {
        Box(
            Modifier.size(22.dp).align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .clip(CircleShape).background(if (checked) C.Ink else C.Muted)
        )
    }
}

@Composable
fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (sub.isNotEmpty()) Text(sub, color = C.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        PToggle(checked, onChange)
    }
}

@Composable
fun BottomNav(tab: Int, onTab: (Int) -> Unit) {
    val items = listOf("METER", "APPS", "HISTORY", "MORE")
    Row(
        Modifier.fillMaxWidth().background(C.Bg2)
            .border(1.dp, C.Border, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp)
    ) {
        for (i in items.indices) {
            val sel = tab == i
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onTab(i) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.width(22.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (sel) C.Gold else Color.Transparent))
                Spacer(Modifier.height(5.dp))
                Text(items[i], color = if (sel) C.Gold else C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }
        }
    }
}

@Composable
fun DailyChart(values: List<Float>, highlightLast: Boolean, color: Color, modifier: Modifier = Modifier, avgLine: Float = 0f) {
    Canvas(modifier.fillMaxWidth().height(130.dp)) {
        val maxV = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val n = values.size.coerceAtLeast(1)
        val gap = 3.dp.toPx()
        val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
        for (i in values.indices) {
            val h = (values[i] / maxV) * (size.height - 6.dp.toPx())
            val x = i * (bw + gap)
            val barColor = if (highlightLast && i == values.size - 1) C.Gold else color
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, size.height - h.coerceAtLeast(1f)),
                size = Size(bw, h.coerceAtLeast(1f)),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
        if (avgLine > 0f) {
            val y = size.height - ((avgLine / maxV).coerceIn(0f, 1f) * (size.height - 6.dp.toPx()))
            val dash = 7.dp.toPx()
            val space = 5.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(
                    color = C.Text.copy(alpha = 0.7f),
                    start = Offset(x, y),
                    end = Offset(minOf(x + dash, size.width), y),
                    strokeWidth = 2.dp.toPx()
                )
                x += dash + space
            }
        }
    }
}

fun gaugeColor(pct: Float): Color = when {
    pct >= 1f -> C.Danger
    pct >= 0.9f -> C.Orange
    pct >= 0.8f -> C.Gold
    else -> C.Emerald
}

@Composable
fun BudgetBar(todayMb: Double, budgetMb: Double, modifier: Modifier = Modifier) {
    val safe = budgetMb.coerceAtLeast(0.1)
    val rawFrac = (todayMb / safe).toFloat()
    val frac by animateFloatAsState(targetValue = rawFrac.coerceIn(0f, 1f), animationSpec = tween(500), label = "budget")
    val over = todayMb > budgetMb
    val col = when {
        rawFrac >= 1f -> C.Danger
        rawFrac >= 0.8f -> C.Orange
        else -> C.Mint
    }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("TODAY vs DAILY BUDGET", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(
                if (over) "over by " + fmtMb(todayMb - budgetMb) else fmtMb(budgetMb - todayMb) + " left today",
                color = if (over) C.Danger else C.Mint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.Bg2)) {
            if (frac > 0f) {
                Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(col))
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(fmtMb(todayMb) + " of " + fmtMb(budgetMb) + " today", color = C.Dim, fontSize = 10.sp)
    }
}

@Composable
fun HourHeat(values: List<Float>, modifier: Modifier = Modifier) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val anim by animateFloatAsState(targetValue = if (started) 1f else 0f, animationSpec = tween(450), label = "heat")
    Canvas(modifier.fillMaxWidth().height(110.dp)) {
        val maxV = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val n = 24
        val gap = 2.dp.toPx()
        val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
        for (i in 0 until n) {
            val v = if (i < values.size) values[i] / maxV else 0f
            val h = (v * anim) * (size.height - 4.dp.toPx())
            val x = i * (bw + gap)
            val col = when {
                v >= 0.8f -> C.Danger
                v >= 0.55f -> C.Orange
                v >= 0.3f -> C.Gold
                else -> C.Cyan
            }
            val alpha = (0.18f + 0.82f * v).coerceIn(0.18f, 1f)
            drawRoundRect(
                color = col.copy(alpha = alpha),
                topLeft = Offset(x, size.height - h.coerceAtLeast(2.dp.toPx())),
                size = Size(bw, h.coerceAtLeast(2.dp.toPx())),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
fun CycleChart(values: List<Float>, quota: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(110.dp)) {
        val maxV = maxOf(values.maxOrNull() ?: 0f, quota, 1f)
        val n = values.size.coerceAtLeast(1)
        val gap = 6.dp.toPx()
        val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(2f)
        for (i in values.indices) {
            val h = (values[i] / maxV) * (size.height - 6.dp.toPx())
            val x = i * (bw + gap)
            val over = values[i] > quota
            drawRoundRect(
                color = if (over) C.Danger else if (i == values.size - 1) C.Gold else C.Emerald,
                topLeft = Offset(x, size.height - h.coerceAtLeast(1f)),
                size = Size(bw, h.coerceAtLeast(1f)),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
        if (quota > 0f) {
            val y = size.height - ((quota / maxV).coerceIn(0f, 1f) * (size.height - 6.dp.toPx()))
            val dash = 7.dp.toPx()
            val space = 5.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(color = C.Gold, start = Offset(x, y), end = Offset(minOf(x + dash, size.width), y), strokeWidth = 2.dp.toPx())
                x += dash + space
            }
        }
    }
}
