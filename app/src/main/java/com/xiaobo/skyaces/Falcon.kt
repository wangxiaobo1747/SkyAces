package com.xiaobo.skyaces

import kotlin.math.*

/** 赤隼。预警、入场、攻击与转阶段连续使用同一模拟时钟。 */
class Falcon(val number: Int, level: Int, duel: Boolean = false) {
    companion object {
        const val INTRO = 2.4f
        const val MUZZLE = 43f
        const val BEAM_RADIUS = 11f
        const val POINTS = 3000L
    }
    val health = if (duel) 270 else 90 + 42 * level + (number - 1) * 120
    var hp = health.toFloat()
        private set
    var trail = 1f
        private set
    var age = 0f
        private set
    var x = 180f
        private set
    var y = -70f
        private set
    var flash = 0f
        private set
    var rage = false
        private set
    val active get() = age >= INTRO
    var charge = 0f
        private set
    var beam = 0f
        private set
    private var cooldown = .65f
    private var cycle = 0
    private var pursuit = 0f

    fun overlaps(px: Float, py: Float, w: Float, h: Float): Boolean {
        val dx = abs(px - x)
        val dy = py - y
        return active && ((dx < 19+w && abs(dy) < 41+h) ||
            (dx < 73+w && abs(dy+3) < 14+h) ||
            (abs(dx-39) < 12+w && abs(dy) < 25+h))
    }

    fun hit(damage: Float = 1f) {
        hp = remainingHp(hp, damage)
        flash = .052f
    }

    fun update(dt: Float, height: Float, playerX: Float, bullets: MutableList<Shot>, sound: (Cue)->Unit) {
        age += dt
        flash = max(0f, flash-dt)
        trail = max(hp/health, trail-dt*.24f)
        val altitude = height*.16f + 91f
        if (!active) {
            val p = ((age-1.1f)/(INTRO-1.1f)).coerceIn(0f,1f)
            y = -70f + (altitude+70) * (1-(1-p)*(1-p)*(1-p))
            return
        }
        val t = age-INTRO
        y = altitude + 11*sin(t*1.8f)
        if (!rage && hp*2 <= health) {
            rage = true
            cycle = 0
            cooldown = .25f
            sound(Cue.WARNING)
        }
        if (charge>0f) {
            charge = max(0f, charge-dt)
            if (charge==0f) {
                beam = .58f
                sound(Cue.BEAM)
            }
            return
        }
        if (beam>0f) {
            beam = max(0f, beam-dt)
            return
        }
        // 架机横移，蓄力开始后锁定位置，留出完整的闪避时间。
        val laserNext = rage && cycle%3==0
        val target = if (laserNext) playerX.coerceIn(84f,276f) else 180 + 94*sin(t*1.03f)
        val speedLimit = if (laserNext) 218f else 115f
        x += ((target-x)*dt*6f).coerceIn(-speedLimit*dt,speedLimit*dt)
        cooldown -= dt
        if (cooldown>0f) return
        if (laserNext && abs(target-x)>6 && pursuit<.78f) {
            pursuit += dt
            return
        }
        pursuit = 0f
        val speed = (if (rage) 174f else 151f) + 48f * (number - 1) / (number + 5)
        when {
            laserNext -> {
                charge = 1.05f
                sound(Cue.LOCK)
            }
            cycle%2==0 -> {
                val n = if (rage) 3 else 2
                for (i in -n..n) {
                    val angle = i*.29f
                    bullets.add(Shot(x,y+MUZZLE,sin(angle)*speed,cos(angle)*speed,5f))
                }
                sound(Cue.CANNON)
            }
            else -> {
                for (side in -1..1 step 2) {
                    val a = x + side*39
                    val drift = ((playerX-a)*.42f).coerceIn(-65f,65f)
                    bullets.add(Shot(a,y+26,drift,speed,7f))
                    bullets.add(Shot(a,y+8,drift,speed,5f))
                }
                sound(Cue.CANNON)
            }
        }
        cycle++
        cooldown = (if (rage) .95f else 1.24f) * (1f - .25f * (number - 1) / (number + 4))
    }
}
