package com.catjiang.xiaozhangben.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.catjiang.xiaozhangben.BuildConfig
import com.catjiang.xiaozhangben.R
import com.catjiang.xiaozhangben.data.SaveSound

private val SaveSound.resource: Int?
    get() = when (this) {
        SaveSound.GLASS -> R.raw.save_glass
        SaveSound.BELL -> R.raw.save_bell
        SaveSound.DROP -> R.raw.save_drop
        SaveSound.WOOD -> R.raw.save_wood
        SaveSound.OFF -> null
    }

/** 页面进入时解码保存、删除及试听短音。同一时刻只允许一个声音。 */
internal class SaveSoundPlayer(private val context: Context) {
    // 系统触控音量可能单独静音。记账音效由用户主动选择，跟随媒体音量。
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private var pool: SoundPool? = null
    private val samples = mutableMapOf<Int, Int>()
    private val ready = mutableSetOf<Int>()
    private var fallback: MediaPlayer? = null
    private var stream = 0

    fun prepare() {
        try {
            val player = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(attributes).build()
            pool = player
            player.setOnLoadCompleteListener { source, sample, status ->
                if (source !== pool) return@setOnLoadCompleteListener
                if (status == 0) ready.add(sample)
                else Log.w("SaveSound", "短音解码失败，改用媒体播放器，状态码 $status")
            }
            val resources = SaveSound.entries.mapNotNull { it.resource } + R.raw.delete_whoosh
            for (res in resources) samples[res] = player.load(context, res, 1)
        } catch (e: RuntimeException) {
            Log.w("SaveSound", "音效加载失败", e)
        }
    }

    fun play(sound: SaveSound) = playResource(sound.resource, "save")

    fun playDelete() = playResource(R.raw.delete_whoosh, "delete")

    private fun playResource(resource: Int?, action: String) {
        // 再次试听、选关闭或离开界面时，取消尚在准备中的备选播放。
        releaseFallback()
        val player = pool
        try {
            if (stream != 0) player?.stop(stream)
            stream = 0
            val sample = samples[resource]
            if (player != null && sample != null && sample in ready) {
                stream = player.play(sample, 1f, 1f, 1, 0, 1f)
                if (stream != 0) {
                    if (BuildConfig.DEBUG) Log.d("SaveSound", "action=$action USAGE_MEDIA SoundPool stream=$stream")
                    return
                }
                Log.w("SaveSound", "短音播放未启动，改用媒体播放器")
            }
        } catch (e: RuntimeException) {
            Log.w("SaveSound", "短音播放失败，改用媒体播放器", e)
        }
        // 冷启动解码未完成、设备不支持 SoundPool 或 play 返回 0 时也能响一次。
        if (resource == null) return
        try {
            val media = MediaPlayer()
            fallback = media
            media.setAudioAttributes(attributes)
            requireNotNull(context.resources.openRawResourceFd(resource)).use { media.setDataSource(it) }
            media.setOnPreparedListener {
                if (it === fallback) {
                    try {
                        it.start()
                        if (BuildConfig.DEBUG) Log.d("SaveSound", "action=$action USAGE_MEDIA MediaPlayer started")
                    } catch (e: IllegalStateException) {
                        releaseFallback()
                        Log.w("SaveSound", "音效启动失败", e)
                    }
                }
            }
            media.setOnCompletionListener { if (it === fallback) releaseFallback() }
            media.setOnErrorListener { failed, what, extra ->
                Log.w("SaveSound", "媒体播放器错误 $what/$extra")
                if (failed === fallback) releaseFallback()
                true
            }
            media.prepareAsync()
        } catch (e: Exception) {
            releaseFallback()
            Log.w("SaveSound", "音效播放失败", e)
        }
    }

    private fun releaseFallback() {
        fallback?.release()
        fallback = null
    }

    fun release() {
        releaseFallback()
        pool?.release()
        pool = null
        stream = 0
        samples.clear()
        ready.clear()
    }
}

@Composable
internal fun rememberSaveSoundPlayer(): SaveSoundPlayer {
    val context = LocalContext.current.applicationContext
    val sounds = remember(context) { SaveSoundPlayer(context) }
    DisposableEffect(sounds) {
        sounds.prepare()
        onDispose { sounds.release() }
    }
    return sounds
}
