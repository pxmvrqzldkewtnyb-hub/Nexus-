package com.nexus.desktop.animations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.nexus.desktop.common.AnimationPreset

object AnimationEngine {

    fun durationMs(preset: AnimationPreset, baseMs: Int = 220): Int = when (preset) {
        AnimationPreset.OFF -> 0
        AnimationPreset.REDUCED -> (baseMs * 0.45f).toInt().coerceAtLeast(40)
        AnimationPreset.NORMAL -> baseMs
        AnimationPreset.HIGH -> (baseMs * 1.35f).toInt()
    }

    fun windowSpec(preset: AnimationPreset): FiniteAnimationSpec<Dp> = when (preset) {
        AnimationPreset.OFF -> tween(durationMillis = 0)
        AnimationPreset.REDUCED -> tween(durationMillis = 100, easing = FastOutSlowInEasing)
        AnimationPreset.NORMAL -> spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        AnimationPreset.HIGH -> spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    fun floatSpec(preset: AnimationPreset, baseMs: Int = 180): FiniteAnimationSpec<Float> = when (preset) {
        AnimationPreset.OFF -> tween(durationMillis = 0)
        AnimationPreset.REDUCED -> tween(durationMillis = 80, easing = FastOutSlowInEasing)
        AnimationPreset.NORMAL -> tween(durationMillis = baseMs, easing = FastOutSlowInEasing)
        AnimationPreset.HIGH -> spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    fun offsetSpec(preset: AnimationPreset): FiniteAnimationSpec<IntOffset> = when (preset) {
        AnimationPreset.OFF -> tween(durationMillis = 0)
        AnimationPreset.REDUCED -> tween(durationMillis = 90, easing = FastOutSlowInEasing)
        AnimationPreset.NORMAL -> spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        AnimationPreset.HIGH -> spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
}
