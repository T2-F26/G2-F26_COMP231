package com.example.medclock.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

// Lightweight vector-style icons; no additional dependency or network resource.
enum class MedSymbol { Health, Medication, Calendar, Add, Clock, Chevron, Back, Stock, Bell, Edit, Location, Notes }

@Composable
fun MedClockIcon(symbol: MedSymbol, modifier: Modifier = Modifier.size(24.dp), color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val s = minOf(size.width, size.height)
        val ox = (size.width - s) / 2
        val oy = (size.height - s) / 2
        fun point(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
        val w = s * .075f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(color, point(x1, y1), point(x2, y2), strokeWidth = w, cap = StrokeCap.Round)
        }
        fun rounded(x: Float, y: Float, width: Float, height: Float, radius: Float) {
            drawRoundRect(color, point(x, y), Size(width*s, height*s), CornerRadius(radius*s), style = Stroke(w))
        }
        when (symbol) {
            MedSymbol.Health, MedSymbol.Add -> {
                line(.5f,.23f,.5f,.77f); line(.23f,.5f,.77f,.5f)
            }
            MedSymbol.Medication -> rotate(-42f, pivot = point(.5f,.5f)) {
                rounded(.14f,.32f,.72f,.36f,.18f); line(.5f,.33f,.5f,.67f)
            }
            MedSymbol.Calendar -> {
                rounded(.15f,.21f,.70f,.65f,.10f); line(.15f,.40f,.85f,.40f)
                line(.32f,.12f,.32f,.29f); line(.68f,.12f,.68f,.29f)
                drawCircle(color, .045f*s, point(.38f,.58f)); drawCircle(color, .045f*s, point(.62f,.58f))
            }
            MedSymbol.Clock -> {
                drawCircle(color,.34f*s,point(.5f,.5f),style=Stroke(w)); line(.5f,.29f,.5f,.5f); line(.5f,.5f,.66f,.6f)
            }
            MedSymbol.Chevron -> { line(.4f,.25f,.65f,.5f); line(.65f,.5f,.4f,.75f) }
            MedSymbol.Back -> { line(.7f,.5f,.22f,.5f); line(.22f,.5f,.47f,.25f); line(.22f,.5f,.47f,.75f) }
            MedSymbol.Stock -> { rounded(.18f,.33f,.64f,.50f,.09f); rounded(.29f,.14f,.42f,.19f,.05f); line(.18f,.52f,.82f,.52f) }
            MedSymbol.Bell -> {
                drawArc(color,180f,180f,false,point(.24f,.15f),Size(.52f*s,.52f*s),style=Stroke(w))
                line(.24f,.41f,.19f,.69f); line(.76f,.41f,.81f,.69f); line(.19f,.69f,.81f,.69f); line(.42f,.83f,.58f,.83f)
            }
            MedSymbol.Location -> {
                val pin = Path().apply {
                    moveTo(point(.5f,.87f).x, point(.5f,.87f).y)
                    val a = point(.31f,.67f); val b = point(.21f,.49f); val c = point(.21f,.35f)
                    cubicTo(a.x,a.y,b.x,b.y,c.x,c.y)
                    val d = point(.21f,.02f); val e = point(.79f,.02f); val f = point(.79f,.35f)
                    cubicTo(d.x,d.y,e.x,e.y,f.x,f.y)
                    val g = point(.79f,.49f); val h = point(.69f,.67f); val i = point(.5f,.87f)
                    cubicTo(g.x,g.y,h.x,h.y,i.x,i.y); close()
                }
                drawPath(pin, color, style = Stroke(w))
                drawCircle(color, .105f*s, point(.5f,.34f), style = Stroke(w))
            }
            MedSymbol.Notes -> {
                rounded(.20f,.12f,.60f,.76f,.08f)
                line(.33f,.33f,.67f,.33f); line(.33f,.50f,.67f,.50f); line(.33f,.67f,.55f,.67f)
            }
            MedSymbol.Edit -> { line(.24f,.76f,.74f,.26f); line(.24f,.76f,.22f,.55f); line(.22f,.55f,.72f,.18f); line(.72f,.18f,.82f,.28f); line(.24f,.76f,.45f,.74f); line(.45f,.74f,.82f,.28f) }
        }
    }
}

@Composable
fun MedIconTile(symbol: MedSymbol, modifier: Modifier = Modifier, accent: Boolean = true) {
    Surface(modifier = modifier.size(48.dp), shape = MaterialTheme.shapes.medium,
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer) {
        Box(contentAlignment = Alignment.Center) { MedClockIcon(symbol) }
    }
}

@Composable
fun MedSectionCard(title: String, symbol: MedSymbol, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MedIconTile(symbol, Modifier.size(48.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            content()
        }
    }
}
