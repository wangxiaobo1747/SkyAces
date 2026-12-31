package com.xiaobo.skyaces

import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.*
import kotlin.math.*

class GameView(context: Context) : View(context) {
    private val prefs = context.getSharedPreferences("sky", Context.MODE_PRIVATE)
    private val audio = GameAudio(context).apply { enabled = prefs.getBoolean("sound",true) }
    private val battle = Battle(sound = ::feedback)
    private val art = Art(context.assets)
    private val hud = Hud(art).apply {
        best = loadBest()
        sound = audio.enabled
        haptics = prefs.getBoolean("haptics",true)
        fastest = prefs.getInt("fastest",0)
    }
    private val scene = Scene(art,hud)
    private var scale = 1f
    private var leftEdge = 0f
    private var topEdge = 0f
    private var last = 0L
    private var remaining = 0f
    private var pointer = -1
    private var lastX = 0f
    private var lastY = 0f
    private var requested: Action? = null
    private var released = false
    private var cutout = 0

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= 28) cutout = insets.displayCutout?.safeInsetTop ?: 0
        layoutField(width,height)
        return super.onApplyWindowInsets(insets)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = layoutField(w,h)

    private fun layoutField(w: Int, h: Int) {
        if (w<=0 || h<=0) return
        scale = min(w/360f,h/574f)
        leftEdge = (w-360*scale)/2
        val fieldHeight = min(h/scale,900f)
        topEdge = (h-fieldHeight*scale)/2
        if (battle.height != fieldHeight) battle.resize(fieldHeight)
        hud.top = max(38f,(cutout-topEdge)/scale+26).coerceAtMost(76f)
    }

    private fun feedback(cue: Cue) {
        if (cue==Cue.WARNING) audio.switchTrack(true)
        if (cue==Cue.START || cue==Cue.VICTORY) audio.switchTrack(false)
        audio.cue(cue)
        if (!hud.haptics) return
        when (cue) {
            Cue.HURT, Cue.BOOM, Cue.BEAM -> performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            Cue.CHAIN, Cue.LEVEL, Cue.VICTORY -> performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            else -> Unit
        }
    }

    // getLong throws for the Int saved by older builds, even with a default.
    private fun loadBest(): Long = when (val saved = prefs.all["best"]) {
        is Long -> saved.coerceAtLeast(0L)
        is Int -> saved.toLong().coerceAtLeast(0L).also {
            prefs.edit().putLong("best",it).apply()
        }
        else -> 0L
    }

    private fun remember() {
        if (battle.challenge) {
            if (battle.phase==Phase.WON) {
                val tenths = (battle.clearTime*10).roundToInt()
                if (hud.fastest==0 || tenths<hud.fastest) {
                    hud.fastest = tenths
                    hud.record = true
                    prefs.edit().putInt("fastest",tenths).apply()
                }
            }
            return
        }
        if (battle.score > hud.best) {
            hud.best = battle.score
            hud.record = true
            prefs.edit().putLong("best",hud.best).apply()
        }
    }

    private fun resetTouch() {
        pointer = -1
        hud.pressed = null
        requested = null
    }

    fun freeze() {
        if (released) return
        battle.pause()
        remember()
        resetTouch()
        audio.suspendAudio()
        wake()
    }

    fun wake() {
        last = 0
        invalidate()
    }

    fun release() {
        released = true
        audio.release()
    }

    fun back(): Boolean {
        when (battle.phase) {
            Phase.TITLE -> return false
            Phase.PLAYING, Phase.UPGRADING -> act(Action.PAUSE)
            Phase.PAUSED -> act(Action.RESUME)
            else -> act(Action.HOME)
        }
        return true
    }

    private fun act(action: Action) {
        val restart = action == Action.START || action == Action.RETRY || action == Action.DUEL
        resetTouch()
        when (action) {
            Action.SOUND -> {
                audio.enabled = !audio.enabled
                hud.sound = audio.enabled
                if (!audio.enabled) audio.suspendAudio()
                prefs.edit().putBoolean("sound",audio.enabled).apply()
            }
            Action.HAPTICS -> {
                hud.haptics = !hud.haptics
                prefs.edit().putBoolean("haptics",hud.haptics).apply()
                if (hud.haptics) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            Action.HELP -> battle.help()
            Action.HOME, Action.BACK -> battle.title()
            Action.PAUSE -> { battle.pause(); remember(); audio.suspendAudio() }
            Action.RESUME -> battle.resume()
            Action.RATE -> battle.choose(Upgrade.RATE)
            Action.POWER -> battle.choose(Upgrade.POWER)
            Action.DUEL, Action.RETRY, Action.START -> {
                hud.record = false
                hud.endTime = 0f
                hud.showHint = action == Action.START
                remaining = 0f
                battle.start(action==Action.DUEL || (action==Action.RETRY && battle.challenge))
            }
        }
        if (!restart) audio.cue(Cue.CLICK)
        audio.sync(battle.phase,restart)
        wake()
    }

    override fun performClick(): Boolean {
        super.performClick()
        val action = requested ?: when (battle.phase) {
            Phase.TITLE -> Action.START
            Phase.HELP -> Action.BACK
            Phase.PLAYING -> Action.PAUSE
            Phase.UPGRADING -> return false
            Phase.PAUSED -> Action.RESUME
            Phase.OVER, Phase.WON -> Action.RETRY
        }
        act(action)
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (released) return false
        val index = event.actionIndex
        val id = event.getPointerId(index)
        val x = (event.getX(index)-leftEdge)/scale
        val y = (event.getY(index)-topEdge)/scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val action = hud.hit(x,y)
                if (pointer != -1 && action != Action.PAUSE) return true
                pointer = id
                lastX = x
                lastY = y
                requested = action
                hud.pressed = action
            }
            MotionEvent.ACTION_MOVE -> {
                val i = event.findPointerIndex(pointer)
                if (i < 0) return true
                val px = (event.getX(i)-leftEdge)/scale
                val py = (event.getY(i)-topEdge)/scale
                if (requested==null) {
                    if (abs(px-lastX) + abs(py-lastY) > 1f) hud.showHint = false
                    battle.drag(px-lastX,py-lastY)
                }
                else hud.pressed = requested?.takeIf { hud.hit(px,py)==it }
                lastX = px
                lastY = py
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> if (pointer==id) {
                val action = requested
                if (action!=null && hud.hit(x,y)==action) performClick()
                else if (action==null) battle.drag(x-lastX,y-lastY)
                resetTouch()
            }
            MotionEvent.ACTION_CANCEL -> resetTouch()
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (released) return
        val now = System.nanoTime()
        val elapsed = if (last==0L) 0f else ((now-last)*1e-9f).coerceIn(0f,.08f)
        last = now
        if (battle.phase==Phase.PLAYING) {
            remaining += elapsed
            while (remaining >= Battle.DT && battle.phase == Phase.PLAYING) {
                battle.step()
                remaining -= Battle.DT
            }
            if (battle.phase!=Phase.PLAYING) {
                remaining = 0f
                remember()
                resetTouch()
                audio.sync(battle.phase)
            }
        } else if (battle.phase == Phase.TITLE) hud.clock += elapsed
        else if (battle.phase == Phase.OVER) hud.endTime += elapsed

        canvas.drawColor(INK)
        canvas.save()
        canvas.translate(leftEdge,topEdge)
        canvas.scale(scale,scale)
        canvas.clipRect(0f,0f,360f,battle.height)
        scene.draw(canvas,battle)
        canvas.restore()
        if (battle.phase==Phase.PLAYING || battle.phase==Phase.TITLE ||
            (battle.phase==Phase.OVER && hud.endTime < .6f)) postInvalidateOnAnimation()
    }
}
