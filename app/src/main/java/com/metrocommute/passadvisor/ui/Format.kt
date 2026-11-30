package com.metrocommute.passadvisor.ui

import kotlin.math.abs

/** 分转元，去掉无意义的尾零：467 -> 4.67，460 -> 4.6，400 -> 4。 */
fun formatYuan(cents: Int): String {
    val sign = if (cents < 0) "-" else ""
    val absolute = abs(cents)
    val yuan = absolute / 100
    val fen = absolute % 100
    return when {
        fen == 0 -> "$sign$yuan"
        fen % 10 == 0 -> "$sign$yuan.${fen / 10}"
        else -> "$sign$yuan.${fen.toString().padStart(2, '0')}"
    }
}

fun formatYuanWithSymbol(cents: Int): String = "¥${formatYuan(cents)}"

fun formatSignedYuan(cents: Int): String {
    val prefix = if (cents > 0) "+" else ""
    return prefix + formatYuanWithSymbol(cents)
}

fun formatPerRide(cents: Int): String = "¥${formatYuan(cents)}/次"