package com.xiaobo.skyaces

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class FalconTest {
    private val cues = mutableListOf<Cue>()
    private val g = Battle(Random(9)) { cues.add(it) }
    private fun runTicks(n: Int) = repeat(n) { g.step() }
    private fun eliminate(count: Int) {
        repeat(count) { g.enemies.add(Enemy(Kind.SCOUT,70f,155f)) }
        g.drops.add(Drop(Supply.BOMB,g.x,g.y))
        g.step()
        if (g.phase == Phase.UPGRADING) g.choose(Upgrade.POWER)
    }

    @Test fun upgradeMilestonesChangeActualFirePatterns() {
        g.start()
        g.enemies.clear()
        eliminate(5)
        assertEquals(2,g.level)
        g.shots.clear()
        runTicks(18)
        assertEquals(2,g.shots.size)
        assertTrue(g.shots.all { it.vx==0f })
        eliminate(9)
        assertEquals(3,g.level)
        g.shots.clear()
        runTicks(18)
        assertEquals(2,g.shots.count { abs(it.vx)>100 })
        eliminate(12)
        assertEquals(4,g.level)
        g.step() // The pickup is collected after firing, so the new formation fires on the next tick.
        assertEquals(2,g.shots.count { it.wing })
        assertEquals(26,g.longest)
        assertEquals(2600L,g.score)
        assertEquals(3,cues.count { it==Cue.LEVEL })
        g.start()
        assertEquals(1,g.level)
        assertEquals(0,g.longest)
        assertFalse(g.shots.any { it.wing })
    }

    @Test fun comboWindowFreezesAndExpiresWithoutDowngrading() {
        g.start()
        g.enemies.clear()
        eliminate(5)
        g.pause()
        runTicks(800)
        assertEquals(5,g.combo)
        g.resume()
        runTicks(362)
        assertEquals(0,g.combo)
        assertEquals(5,g.longest)
        assertEquals(2,g.level)
    }

    @Test fun bossIntroIsProtectedAndFanFires() {
        g.start(true)
        val f = g.boss!!
        assertEquals(1f,g.shotDamage)
        runTicks(220)
        assertFalse(f.active)
        assertEquals(f.health.toFloat(),f.hp)
        assertTrue(g.threats.isEmpty() && g.shots.isEmpty())
        runTicks(160)
        assertEquals(5,g.threats.size)
        assertTrue(g.threats.first().vx<0 && g.threats.last().vx>0)
        assertFalse(f.rage)
        assertTrue(g.enemies.isEmpty())
    }

    private fun enterLock(): Falcon {
        g.start(true)
        val f = g.boss!!
        runTicks(290)
        repeat(f.health/2) { f.hit() }
        repeat(180) {
            g.step()
            if (f.charge>0f) return f
        }
        error("No beam warning")
    }

    @Test fun laserWarningIsStationaryAndRespectsPauseAndGrace() {
        val f = enterLock()
        assertTrue(f.rage)
        val x = f.x
        g.pause()
        runTicks(300)
        assertEquals(1.05f,f.charge)
        g.resume()
        runTicks(119)
        assertEquals(x,f.x)
        assertEquals(3,g.lives)
        runTicks(15)
        assertTrue(f.beam>0)
        assertEquals(2,g.lives)
        runTicks(65)
        assertEquals(2,g.lives)
        assertEquals(0f,f.beam)
        assertEquals(1,cues.count { it==Cue.BEAM })
    }

    @Test fun dodgeAfterLockAndRestartDuringBeam() {
        val f = enterLock()
        val lock = f.x
        g.drag(120f,0f)
        runTicks(140)
        assertTrue(f.beam>0)
        assertEquals(lock,f.x)
        assertEquals(3,g.lives)
        g.pause()
        g.start()
        assertNull(g.boss)
        assertEquals(0,g.bosses)
        assertEquals(0f,g.victory)
        assertFalse(g.challenge)
    }

    @Test fun shieldBlocksLaser() {
        enterLock()
        g.drops.add(Drop(Supply.SHIELD,g.x,g.y))
        runTicks(180)
        assertEquals(3,g.lives)
        assertTrue(g.shield>0f)
    }

    @Test fun duelHasOneSettlementAndStableTime() {
        g.start(true)
        runTicks(310)
        val f = g.boss!!
        repeat(f.health+4) { g.shots.add(Shot(f.x,f.y,0f,-535f,3f)) }
        g.step()
        val end = g.time
        assertNull(g.boss)
        assertEquals(3000L,g.score)
        assertTrue(g.threats.isEmpty())
        assertEquals(1,g.bosses)
        runTicks(400)
        assertEquals(Phase.WON,g.phase)
        assertEquals(end,g.clearTime)
        assertEquals(1,cues.count { it==Cue.VICTORY })
        g.start(true)
        assertEquals(0f,g.clearTime)
        assertEquals(4,g.level)
        assertEquals(0L,g.score)
    }

    @Test fun normalModeRepeatsBossAndRestoresLife() {
        g.start()
        repeat(2400) {
            if (it%120==0) g.drops.add(Drop(Supply.SHIELD,g.x,g.y))
            g.step()
            while (g.phase == Phase.UPGRADING) g.choose(Upgrade.POWER)
        }
        assertNotNull(g.boss)
        runTicks(300)
        val oldScore = g.score
        val oldLives = g.lives
        eliminate(0)
        assertEquals(oldScore+3000,g.score)
        assertEquals(minOf(5,oldLives+1),g.lives)
        assertEquals(2,g.wave)
        assertNull(g.boss)
        repeat(24*Battle.HZ+2) {
            if (it%120==0) g.drops.add(Drop(Supply.SHIELD,g.x,g.y))
            g.step()
            while (g.phase == Phase.UPGRADING) g.choose(Upgrade.POWER)
        }
        assertEquals(Phase.PLAYING,g.phase)
        assertEquals(2,g.boss?.number)
    }
}
