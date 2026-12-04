package com.scriptable.android

import kotlin.math.abs

object ScriptVisuals {

    fun colorFor(name: String): Int {
        val lower = name.lowercase()
        return when {
            lower.contains("water") -> 0xFF5B6BF0.toInt()
            lower.contains("распис") || lower.contains("schedule") -> 0xFF8CC63F.toInt()
            lower.contains("kgtt") -> 0xFFFF8C1A.toInt()
            else -> {
                val palette = intArrayOf(
                    0xFF5B6BF0.toInt(),
                    0xFF8CC63F.toInt(),
                    0xFFFF8C1A.toInt(),
                    0xFF5E5CE6.toInt(),
                    0xFFFF375F.toInt(),
                    0xFF30D158.toInt()
                )
                palette[abs(name.hashCode()) % palette.size]
            }
        }
    }

    fun iconFor(name: String): Int {
        val lower = name.lowercase()
        return when {
            lower.contains("water") -> R.drawable.ic_drop
            lower.contains("распис") || lower.contains("schedule") -> R.drawable.ic_wand
            else -> R.drawable.ic_code
        }
    }
}
