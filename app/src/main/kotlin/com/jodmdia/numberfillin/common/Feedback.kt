package com.jodmdia.numberfillin.common

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.jodmdia.numberfillin.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Two quiet sounds. Nothing is loaded until the player turns sound on. */
@Singleton
class Sounds @Inject constructor(@param:ApplicationContext private val context: Context) {
    private var pool: SoundPool? = null
    private var tap = 0
    private var solved = 0

    fun prepare() {
        if (pool != null) return
        pool = SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
            .also {
                tap = it.load(context, R.raw.tap, 1)
                solved = it.load(context, R.raw.solved, 1)
            }
    }

    fun tap() {
        pool?.play(tap, 0.6f, 0.6f, 1, 0, 1f)
    }

    fun solved() {
        pool?.play(solved, 0.7f, 0.7f, 1, 0, 1f)
    }
}
