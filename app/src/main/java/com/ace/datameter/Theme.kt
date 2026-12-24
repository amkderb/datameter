package com.ace.datameter

import android.graphics.Color as AColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

object C {
    var light by mutableStateOf(false)

    val Bg get() = if (light) Color(0xFFF2F6FC) else Color(0xFF050B18)
    val Bg2 get() = if (light) Color(0xFFFFFFFF) else Color(0xFF081226)
    val Card get() = if (light) Color(0xFFFFFFFF) else Color(0xFF0C1B35)
    val Card2 get() = if (light) Color(0xFFE7EEF9) else Color(0xFF10243F)
    val Border get() = if (light) Color(0xFFBFD0E6) else Color(0xFF1F3B60)
    val Emerald get() = if (light) Color(0xFF0E9F6E) else Color(0xFF10B981)
    val Mint get() = if (light) Color(0xFF0B8A5F) else Color(0xFF34D399)
    val Gold get() = if (light) Color(0xFF8A5E00) else Color(0xFFF4C95D)
    val Text get() = if (light) Color(0xFF0B1B33) else Color(0xFFEAF4FF)
    val Muted get() = if (light) Color(0xFF3D5570) else Color(0xFF8CA3BF)
    val Dim get() = if (light) Color(0xFF748BA5) else Color(0xFF4B6584)
    val Danger get() = if (light) Color(0xFFDC2626) else Color(0xFFEF4444)
    val Orange get() = Color(0xFFF97316)
    val Blue get() = if (light) Color(0xFF1D4ED8) else Color(0xFF3B82F6)
    val Cyan get() = if (light) Color(0xFF0E7490) else Color(0xFF22D3EE)
    val Violet get() = Color(0xFFA78BFA)
    val Pink get() = Color(0xFFEC4899)
    val Lime get() = Color(0xFF84CC16)
    val Ink get() = Color(0xFF04130C)
    val Serif = FontFamily.Serif
    val AppColors get() = listOf(Emerald, Gold, Blue, Cyan, Violet, Orange, Pink, Lime)

    fun hex(h: String): Color = try { Color(AColor.parseColor(h)) } catch (_: Throwable) { Emerald }
}
