package com.catjiang.xiaozhangben.ui

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View

/** 新增成功或主动预览时短震一次。系统触感关闭时保持安静。 */
@Suppress("DEPRECATION")
internal fun View.playSaveHaptic() {
    if (!isHapticFeedbackEnabled) return
    try {
        if (Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
        val motor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        }
        if (motor != null && motor.hasVibrator()) {
            val effect = VibrationEffect.createOneShot(50L, 210)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                motor.vibrate(effect, VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build())
            } else {
                motor.vibrate(effect, AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            }
            return
        }
    } catch (_: RuntimeException) {
        // 部分设备会限制直接调用马达。触感失败不能中断已成功的保存或回执。
    }
    performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else HapticFeedbackConstants.VIRTUAL_KEY)
}
