package com.xiaobo.skyaces

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BattleTest {
    private val game = Battle(Random(13)).apply { start(); enemies.clear() }
    private fun stepWithUpgrades() {
        game.step()
        while (game.phase == Phase.UPGRADING) game.choose(Upgrade.POWER)
    }
    private fun advance(n: Int) = repeat(n) { stepWithUpgrades() }
    private fun hit() = game.threats.add(Shot(game.x,game.y,0f,0f,5f))
    private fun supply(type: Supply) = game.drops.add(Drop(type,game.x,game.y))

    @Test fun titleAndHelpAreNonCombatStates() {
        game.title()
        advance(100)
        assertEquals(0f,game.time)
        game.help()
        assertEquals(Phase.HELP,game.phase)
        game.drag(45f,20f)
        advance(100)
        assertEquals(180f,game.x)
        game.title()
        game.start()
        assertEquals(Phase.PLAYING,game.phase)
        assertEquals(4,game.enemies.size)
    }

    @Test fun bulletsDefeatFighterThenLeaveScreen() {
        game.enemies.add(Enemy(Kind.FIGHTER,game.x,game.y-75))
        advance(14)
        assertTrue(game.enemies.single().flash>0f)
        assertEquals(2.2f,game.enemies.single().hp,.0001f)
        advance(36)
        assertEquals(.6f,game.enemies.single().hp,.0001f)
        advance(18)
        assertTrue(game.enemies.isEmpty())
        assertEquals(150L,game.score)
        advance(240)
        assertTrue(game.shots.all { it.y >= -12 && it.vy<0 })
    }

    @Test fun openingEnemiesRequireSustainedFireAndScoreOnlyOnce() {
        for ((kind,hits) in listOf(Kind.SCOUT to 3, Kind.FIGHTER to 4, Kind.ACE to 7, Kind.TANK to 15)) {
            game.start()
            game.enemies.clear()
            val target = Enemy(kind,game.x,game.y-120,cooldown = 10f)
            game.enemies.add(target)
            var count = 0
            var previous = target.hp
            repeat(270) {
                game.step()
                if (target.hp < previous) {
                    count++
                    previous = target.hp
                }
                assertEquals(if (count < hits) 0L else kind.points,game.score)
            }
            assertEquals(kind.name,hits,count)
            assertEquals(1,game.kills)
            assertTrue(game.enemies.isEmpty())
        }
    }

    @Test fun enemyAttacksActuallyReachPlayer() {
        game.enemies.add(Enemy(Kind.TANK,game.x-66,game.y-85,cooldown=0f))
        game.enemies.add(Enemy(Kind.SCOUT,game.x+8,game.y-59,cooldown=0f))
        game.step()
        assertEquals(2,game.threats.size)
        assertTrue(game.threats.any { it.vx>0 && it.vy>0 })
        assertTrue(game.threats.any { it.vx==0f && it.vy>0 })
        game.enemies.clear()
        advance(100)
        assertEquals(2,game.lives)
        assertTrue(game.threats.isEmpty())
    }

    @Test fun shieldExpiresAfterExactly360ActiveTicks() {
        supply(Supply.SHIELD)
        hit()
        game.step()
        assertEquals(3f,game.shield)
        game.pause()
        advance(1200)
        assertEquals(3f,game.shield)
        game.resume()
        repeat(359) {
            game.enemies.clear()
            game.enemies.add(Enemy(Kind.SCOUT,game.x+14,game.y))
            hit()
            stepWithUpgrades()
        }
        assertEquals(3,game.lives)
        assertTrue(game.shield>0f)
        hit()
        game.step()
        assertEquals(0f,game.shield)
        assertEquals(2,game.lives)
    }

    @Test fun bombClearsVisibleEnemiesAndBulletsAndAwardsPoints() {
        game.enemies.add(Enemy(Kind.SCOUT,80f,250f))
        game.enemies.add(Enemy(Kind.TANK,72f,485f))
        game.enemies.add(Enemy(Kind.ACE,100f,-80f))
        hit()
        supply(Supply.BOMB)
        game.step()
        assertEquals(3,game.lives)
        assertEquals(Kind.ACE,game.enemies.single().kind)
        assertTrue(game.threats.isEmpty())
        assertEquals(600L,game.score)
    }

    @Test fun lifeCapAndMultipleHits() {
        repeat(4) { supply(Supply.LIFE); game.step() }
        assertEquals(5,game.lives)
        repeat(4) { hit() }
        game.step()
        assertEquals(4,game.lives)
        hit()
        game.step()
        assertEquals(4,game.lives)
    }

    @Test fun pauseFreezesAllTimersAndMotion() {
        game.start()
        advance(260)
        game.pause()
        fun snapshot() = listOf(game.x,game.y,game.score,game.time,game.scroll,game.fire,
            game.enemies.map { it.cooldown },game.shots.map { it.y },game.threats.map { it.x },
            game.drops.map { it.y },game.islands.map { it.y },game.effects.map { it.age })
        val state = snapshot()
        game.drag(200f,300f)
        advance(2000)
        assertEquals(state,snapshot())
        game.resume()
        game.step()
        assertNotEquals(state,snapshot())
        assertEquals(180f,game.x)
    }

    @Test fun collisionEndsGameAndRetryFullyResets() {
        repeat(3) {
            game.enemies.clear()
            game.enemies.add(Enemy(Kind.FIGHTER,game.x+18,game.y))
            game.step()
            if (it<2) advance(195)
        }
        assertEquals(Phase.OVER,game.phase)
        assertEquals(0,game.lives)
        val end = game.time
        advance(300)
        assertEquals(end,game.time)
        game.start()
        assertEquals(3,game.lives)
        assertEquals(0L,game.score)
        assertEquals(0f,game.grace)
        assertEquals(0f,game.time)
        assertTrue(game.threats.isEmpty() && game.shots.isEmpty() && game.drops.isEmpty())
        assertTrue(game.effects.isEmpty())
        assertEquals(4,game.enemies.size)
    }

    @Test fun extendedFlightAndRepeatedRestartsStayBounded() {
        val rng = Random(42)
        repeat(100) {
            game.resize(if (it%2==0) 574f else 900f)
            game.start()
            repeat(1200) { i ->
                if (i%40==0) game.drag(rng.nextFloat()*600-300,rng.nextFloat()*600-300)
                stepWithUpgrades()
                assertTrue(game.x in 28f..332f && game.y in 108f..game.height-42)
            }
            game.pause()
        }
        game.start()
        repeat(10*60*Battle.HZ) { tick ->
            if (tick%100==0) supply(Supply.SHIELD)
            stepWithUpgrades()
            // At height 900, a four-shot volley can last at most 12 periods.
            // Each wing fires at most 7 simultaneous shots before the oldest exits.
            val cap = when (game.formation) { 1 -> 12; 2 -> 24; 3 -> 48; else -> 62 }
            assertTrue("Level ${game.level}, shots ${game.shots.size}", game.shots.size<=cap)
            assertTrue(game.enemies.size<40 && game.threats.size<100)
            assertTrue(game.islands.size<9 && game.effects.size<100 && game.drops.size<6)
        }
        assertEquals(600f,game.time)
        assertTrue(game.kills>0)
    }
}
