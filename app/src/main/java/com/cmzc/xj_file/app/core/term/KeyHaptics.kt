package com.cmzc.xj_file.app.core.term

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 按键震动（脆的那种）。
 *
 * 这台 vivo 的坑（用 `dumpsys vibrator_manager` 一条条验证过）：
 * 1. `PRIMITIVE_CLICK` / `EFFECT_CLICK` 这类点按原语 → 被归为 `usage: TOUCH`，
 *    系统开了「触摸振动」才播，否则 `ignored_for_settings`；
 * 2. 极短的一次性震动（16ms）同样被归为 TOUCH；
 * 3. 较长的一次性震动（70ms）→ `usage: UNKNOWN`，能正常播。
 *
 * 所以改用「短脉冲 + 一段静默」的波形：总时长够长（能落到 UNKNOWN 分类里正常播放），
 * 但真正震动的只有前 12～20ms，手感仍是干脆的「咔」，而不是拖长的「嗡」。
 */
object KeyHaptics {

    /** 1 最轻，3 最重。 */
    fun vibrate(context: Context, strength: Int) {
        val v = vibratorOf(context) ?: return
        if (!v.hasVibrator()) return
        val s = strength.coerceIn(1, 3)
        val pulse = when (s) {
            1 -> 10L
            2 -> 14L
            else -> 20L
        }
        val amp = when (s) {
            1 -> 170
            2 -> 215
            else -> 255
        }
        // 脉冲后面补一段静默，保证总时长不会短到被系统当成触摸反馈
        val timings = longArrayOf(pulse, 45L)
        val amplitudes = intArrayOf(amp, 0)
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                v.vibrate(
                    effect,
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_UNKNOWN)
                )
            }.onFailure {
                runCatching { v.vibrate(effect) }
            }
        } else {
            runCatching { v.vibrate(effect) }
        }
    }

    private fun vibratorOf(context: Context): Vibrator? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.let { return it }
        }
        @Suppress("DEPRECATION")
        return context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}
