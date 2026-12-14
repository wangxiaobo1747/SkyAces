package com.xiaobo.skyaces

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool

class GameAudio(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val ids = Cue.entries.associateWith { cue ->
        context.assets.openFd("sound/${cue.name.lowercase()}.wav").use { pool.load(it,1) }
    }
    private fun track(context: Context, id: Int) = MediaPlayer.create(context,id)?.apply {
        isLooping = true
        setVolume(.21f,.21f)
    }
    private val flight = track(context,R.raw.flight)
    private val falcon = track(context,R.raw.falcon)
    private var music = flight
    var enabled = true
    fun switchTrack(inBattle: Boolean) {
        val next = if (inBattle) falcon else flight
        if (music===next) return
        val playing = music?.isPlaying==true
        if (playing) music?.pause()
        music = next
        next?.seekTo(0)
        if (playing && enabled) next?.start()
    }
    fun cue(cue: Cue) {
        if (!enabled) return
        val v = when (cue) {
            Cue.FIRE -> .048f
            Cue.HIT -> .1f
            Cue.WARNING, Cue.CANNON, Cue.BEAM, Cue.LOCK -> .14f
            Cue.POP, Cue.CLICK -> .22f
            else -> .28f
        }
        pool.play(ids.getValue(cue),v,v,1,0,1f)
    }
    fun sync(phase: Phase, restart: Boolean = false) {
        if (restart) music?.seekTo(0)
        if (enabled && phase == Phase.PLAYING) music?.start()
        else if (music?.isPlaying == true) music?.pause()
    }
    fun suspendAudio() {
        pool.autoPause()
        if (music?.isPlaying == true) music?.pause()
    }
    fun release() {
        flight?.release()
        falcon?.release()
        pool.release()
    }
}
