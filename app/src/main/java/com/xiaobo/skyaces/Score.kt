package com.xiaobo.skyaces

internal const val WAN = 10_000L
private const val YI = 100_000_000L

// Truncate without rounding up to a milestone the player hasn't reached.
internal fun formatScore(value: Long): String {
    if (value < WAN) return value.toString().padStart(6, '0')
    val unit = if (value < YI) WAN else YI
    val hundredths = (value % unit) / (unit / 100)
    return buildString {
        append(value / unit)
        if (hundredths != 0L) {
            append('.')
            append(hundredths / 10)
            if (hundredths % 10 != 0L) append(hundredths % 10)
        }
        append(if (unit == WAN) '万' else '亿')
    }
}

internal fun addScore(current: Long, points: Long): Long =
    current + minOf(points, Long.MAX_VALUE - current)
