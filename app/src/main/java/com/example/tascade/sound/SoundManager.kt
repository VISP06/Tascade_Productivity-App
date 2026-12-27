package com.example.tascade.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.annotation.RawRes
import com.example.tascade.R

enum class Sound(@RawRes val resId: Int) {
    BUTTON_PRESS(R.raw.button_press),
    HEAVY_CLICK(R.raw.heavy_click),
    PAGE_TURN(R.raw.page_turn),
    TODO_SCRATCH(R.raw.todo_scratch),
    POMODORO_ALARM(R.raw.pomodoro_alarm)
}

/**
 * One SoundPool for the whole app. Sounds that are requested before loading finishes
 * are played as soon as they load. The alarm is de-duplicated, so the alarm receiver
 * and any other caller can never produce two overlapping alarm sounds.
 */
class SoundManager private constructor(context: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val poolIds = HashMap<Sound, Int>()
    private val loaded = HashSet<Int>()
    private val pending = HashSet<Int>()
    private var lastAlarmAt = Long.MIN_VALUE

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            synchronized(this) {
                if (status == 0) {
                    loaded.add(sampleId)
                    if (pending.remove(sampleId)) playLoaded(sampleId)
                }
            }
        }
        synchronized(this) {
            Sound.values().forEach { poolIds[it] = pool.load(context, it.resId, 1) }
        }
    }

    fun play(sound: Sound) {
        synchronized(this) {
            if (sound == Sound.POMODORO_ALARM) {
                val now = SystemClock.elapsedRealtime()
                if (lastAlarmAt != Long.MIN_VALUE && now - lastAlarmAt < ALARM_DEDUPE_MS) return
                lastAlarmAt = now
            }
            val id = poolIds[sound] ?: return
            if (id in loaded) playLoaded(id) else pending.add(id)
        }
    }

    private fun playLoaded(id: Int) {
        pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    companion object {
        private const val ALARM_DEDUPE_MS = 5_000L

        @Volatile
        private var instance: SoundManager? = null

        fun get(context: Context): SoundManager =
            instance ?: synchronized(this) {
                instance ?: SoundManager(context.applicationContext).also { instance = it }
            }
    }
}
