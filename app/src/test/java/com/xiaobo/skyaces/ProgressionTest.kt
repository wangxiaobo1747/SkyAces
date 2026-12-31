package com.xiaobo.skyaces

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ProgressionTest {
    private val g = Battle(Random(32)).apply { start(); enemies.clear() }

    private val rateUpgrades = (Battle.MAX_RATE - 100) / Battle.BONUS_PERCENT

    private fun multikill(n: Int) {
        repeat(n) { g.enemies.add(Enemy(Kind.SCOUT,60f,200f)) }
        g.drops.add(Drop(Supply.BOMB,g.x,g.y))
        g.step()
    }

    @Test fun upgradesWaitForTheExactKillCount() {
        for (threshold in listOf(5,14,26,42,58)) {
            assertEquals(threshold,g.nextLevel)
            multikill(threshold - g.kills - 1)
            assertEquals(Phase.PLAYING,g.phase)
            multikill(1)
            assertEquals(Phase.UPGRADING,g.phase)
            g.choose(Upgrade.POWER)
            assertEquals(threshold,g.previousLevel)
        }
    }

    @Test fun firstBossSurvivesUntilTheLastFullDamageHit() {
        val boss = Falcon(1, 1)
        assertEquals(132,boss.health)
        repeat(164) { boss.hit(g.shotDamage) }
        assertEquals(.8f,boss.hp)
        boss.hit(g.shotDamage)
        assertEquals(0f,boss.hp)
    }

    @Test fun chooseFreezesEverythingAndResumesOnlyOnce() {
        g.choose(Upgrade.POWER)
        assertEquals(100,g.powerPercent)
        multikill(5)
        assertEquals(Phase.UPGRADING, g.phase)
        val t = g.time
        val shot = g.shots.first()
        val oldY = shot.y
        g.drag(50f,0f)
        repeat(1000) { g.step() }
        assertEquals(t,g.time)
        assertEquals(oldY,shot.y)
        assertEquals(3f,g.chainTime)
        g.pause()
        assertEquals(Phase.PAUSED,g.phase)
        g.resume()
        assertEquals(Phase.UPGRADING,g.phase)
        g.choose(Upgrade.POWER)
        g.choose(Upgrade.POWER)
        assertEquals(Phase.PLAYING,g.phase)
        assertEquals(110,g.powerPercent)
        assertEquals(.8f,shot.damage)
        repeat(20) { g.step() }
        assertEquals(180f,g.x)
        assertEquals(.88f,g.shots.last().damage,.0001f)
    }

    @Test fun bombQueuesEveryUpgradeAndWingsPersistAfterLevelFour() {
        multikill(42)
        for (level in 2..5) {
            assertEquals(Phase.UPGRADING,g.phase)
            g.choose(if (level%2==0) Upgrade.RATE else Upgrade.POWER)
            assertEquals(level,g.level)
        }
        assertEquals(Phase.PLAYING,g.phase)
        assertEquals(58,g.nextLevel)
        assertEquals(120,g.ratePercent)
        assertEquals(120,g.powerPercent)
        g.shots.clear()
        repeat(120) { g.step() }
        // 1.2x fire rate gives eight new main volleys and five wing volleys in one second.
        assertEquals(32,g.shots.count { !it.wing })
        assertEquals(10,g.shots.count { it.wing })
        g.shots.forEach { assertEquals(.96f,it.damage,.0001f) }
        g.start()
        assertEquals(100,g.ratePercent)
        assertEquals(100,g.powerPercent)
        assertEquals(1,g.level)
        assertEquals(5,g.nextLevel)
    }

    @Test fun powerAppliesToTanksAndBossWithOverkill() {
        multikill(5)
        g.choose(Upgrade.POWER)
        g.shots.clear()
        val target = Enemy(Kind.TANK,70f,170f)
        g.enemies.add(target)
        repeat(14) { g.shots.add(Shot(target.x,target.y,0f,0f,3f,damage=g.shotDamage)) }
        g.step()
        assertEquals(0f,target.hp)
        assertEquals(6,g.kills)
        assertEquals(1000L,g.score)
        val boss = Falcon(1,4)
        boss.hit(g.shotDamage)
        assertEquals(boss.health-.88f,boss.hp,.0001f)
        boss.hit(boss.health.toFloat())
        assertEquals(0f,boss.hp)
    }

    @Test fun fireCapDoesNotConsumeUpgradeOrBlockPower() {
        multikill(Battle.threshold(rateUpgrades + 1))
        repeat(rateUpgrades) { g.choose(Upgrade.RATE) }
        assertEquals(Battle.MAX_RATE,g.ratePercent)
        g.choose(Upgrade.RATE)
        assertEquals(Phase.UPGRADING,g.phase)
        assertEquals(rateUpgrades+1,g.level)
        g.choose(Upgrade.POWER)
        assertEquals(rateUpgrades+2,g.level)
        assertEquals(Phase.PLAYING,g.phase)
        repeat(400) { g.step(); assertTrue(g.shots.size <= 186) }
    }

    @Test fun laterWavesGrowAndBossDefeatDefersUpgradeUntilAfterExplosion() {
        multikill(4)
        repeat(Battle.HZ*20) {
            g.enemies.clear()
            g.step()
        }
        val f = g.boss!!
        repeat(300) { g.step() }
        g.shots.add(Shot(f.x,f.y,0f,0f,2f,damage=1000f))
        g.step()
        assertEquals(Phase.PLAYING,g.phase)
        assertEquals(2,g.wave)
        assertEquals(135,g.enemyPercent)
        repeat(300) { g.step() }
        assertEquals(Phase.UPGRADING,g.phase)
        g.choose(Upgrade.RATE)
        repeat(60) { g.step() }
        assertTrue(g.enemies.isNotEmpty())
        assertTrue(g.enemies.all { it.maxHp > it.kind.health })
        assertTrue(Falcon(20,4).health > Falcon(19,4).health)
        g.start(true)
        assertEquals(270,g.boss!!.health)
        assertEquals(100,g.ratePercent)
        assertEquals(100,g.enemyPercent)
        assertEquals(4,g.level)
    }

    @Test fun continuedFlightScalesBeyondTwoMinutesWithoutFloodingTheScreen() {
        // Exercise the fastest permitted loadout, including the old 115-second plateau.
        multikill(Battle.threshold(rateUpgrades))
        repeat(rateUpgrades) { g.choose(Upgrade.RATE) }
        var previous = g.enemyPercent
        repeat(600 * Battle.HZ) { tick ->
            if (tick % Battle.HZ == 0) g.drops.add(Drop(Supply.SHIELD,g.x,g.y))
            g.step()
            while (g.phase == Phase.UPGRADING) g.choose(Upgrade.POWER)
            if ((tick+1) % (20*Battle.HZ) == 0) {
                assertTrue(g.enemyPercent > previous)
                previous = g.enemyPercent
            }
            assertTrue(g.shots.size <= 186 && g.threats.size < 100 && g.enemies.size < 40)
        }
        assertTrue(g.bosses >= 6)
        assertTrue(g.time >= 600f)
    }
}
