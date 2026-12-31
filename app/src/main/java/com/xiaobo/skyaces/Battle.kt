package com.xiaobo.skyaces

import kotlin.math.*
import kotlin.random.Random

enum class Phase { TITLE, HELP, PLAYING, UPGRADING, PAUSED, OVER, WON }
enum class Upgrade { RATE, POWER }
enum class Supply(val label: String) { SHIELD("护盾启动"), LIFE("生命 +1"), BOMB("全屏清除") }
enum class Kind(val health: Int, val points: Long, val halfW: Float, val halfH: Float) {
    SCOUT(2, 100, 16f, 11f), FIGHTER(3, 150, 20f, 13f),
    ACE(5, 200, 22f, 16f), TANK(12, 500, 21f, 19f)
}
enum class Cue { CLICK, START, FIRE, HIT, POP, BOOM, HURT, PICKUP, OVER, CANNON, LEVEL, CHAIN, WARNING, LOCK, BEAM, VICTORY }

// Durability and damage change in hundredths. Round each hit so a lethal volley
// cannot leave a sliver of health due to floating-point subtraction.
internal fun remainingHp(hp: Float, damage: Float) = max(0, ((hp - damage) * 100).roundToInt()) / 100f

class Enemy(val kind: Kind, val origin: Float, var y: Float, val speed: Float = 0f,
            var cooldown: Float = 1f, val sway: Float = 0f, strength: Float = 1f) {
    var x = origin
    // Snapshot durability when spawning. A damaged enemy never heals as the wave advances.
    val maxHp = kind.health * strength
    var hp = maxHp
    var age = 0f
    var flash = 0f
    var aim = 0f
}
class Shot(var x: Float, var y: Float, val vx: Float, val vy: Float, val radius: Float, val wing: Boolean = false,
           val damage: Float = 1f)
class Drop(val type: Supply, val origin: Float, var y: Float) { var x = origin }
class Island(val x: Float, var y: Float, val variant: Int)
class Effect(val x: Float, val y: Float, val size: Float, val message: String = "",
             val duration: Float = .55f, delay: Float = 0f) { var age = -delay }

// All positions are in a 360-unit wide playfield. Only step() advances simulation time.
class Battle(private val rng: Random = Random.Default, val sound: (Cue) -> Unit = {}) {
    companion object {
        const val HZ = 120
        const val DT = 1f / HZ
        const val MAX_LIVES = 5
        const val BASE_DAMAGE = .8f
        const val BONUS_PERCENT = 10
        const val MAX_RATE = 300
        const val KILLS_PER_LEVEL = 16
        fun threshold(level: Int) = when (level) {
            1 -> 5
            2 -> 14
            else -> 26 + (level - 3) * KILLS_PER_LEVEL
        }
    }
    var phase = Phase.TITLE
        private set
    var height = 800f
        private set
    private var ticks = 0
    val time get() = ticks.toFloat() / HZ
    var scroll = 0f
        private set
    var score = 0L
        private set
    var kills = 0
        private set
    var lives = 3
        private set
    private var shieldTicks = 0
    val shield get() = shieldTicks.toFloat() / HZ
    var grace = 0f
        private set
    var shock = 0f
        private set
    var damage = 0f
        private set
    var x = 180f
        private set
    var y = 640f
        private set
    var bank = 0f
        private set
    var fire = 0f
        private set
    private var targetX = x
    private var targetY = y
    private var nextFlight = 0f
    private var nextDrop = 0f
    private var dropIndex = 0
    private var nextIsland = 0f
    private var islandIndex = 0
    private var group = 0
    var challenge = false
        private set
    var boss: Falcon? = null
        private set
    var bosses = 0
        private set
    var clearTime = 0f
        private set
    var victory = 0f
        private set
    var impact = 0f
        private set
    var combo = 0
        private set
    var longest = 0
        private set
    var level = 1
        private set
    var levelFlash = 0f
        private set
    var chainTime = 0f
        private set
    private var nextBoss = 20f
    private var wingFire = 0f
    private var lastHit = -1f
    val wave get() = 1 + bosses
    fun wingY(side: Int) = y + 19 + sin(time*5)*3 + max(0f,40-abs(wingX(side)-x))*.6f
    fun wingX(side: Int) = (x+side*47-bank*9).coerceIn(13f,347f)
    val formation get() = min(level, 4)
    val nextLevel get() = threshold(level)
    val previousLevel get() = if (level == 1) 0 else threshold(level - 1)
    var ratePercent = 100
        private set
    var powerPercent = 100
        private set
    // Keep the timed duel comparable with existing best times.
    val baseDamage get() = if (challenge) 1f else BASE_DAMAGE
    val shotDamage get() = baseDamage * powerPercent / 100f
    val firePeriod get() = .145f * 100 / ratePercent
    private val wingPeriod get() = .26f * 100 / ratePercent
    val enemyPercent get() = if (challenge) 100 else 100 + 25 * bosses + 10 * (ticks / (20 * HZ))
    private val strength get() = enemyPercent / 100f
    private val earnedUpgrade get() = !challenge && kills >= nextLevel
    private val canUpgrade get() = earnedUpgrade && victory == 0f

    // Consume a single threshold per tap, including multi-kills from a bomb.
    fun choose(upgrade: Upgrade) {
        if (phase != Phase.UPGRADING) return
        when (upgrade) {
            Upgrade.RATE -> {
                if (ratePercent >= MAX_RATE) return
                val ratio = ratePercent.toFloat() / (ratePercent + BONUS_PERCENT)
                fire *= ratio
                wingFire *= ratio
                ratePercent += BONUS_PERCENT
            }
            Upgrade.POWER -> powerPercent += BONUS_PERCENT
        }
        level++
        levelFlash = 1.25f
        phase = if (earnedUpgrade) Phase.UPGRADING else Phase.PLAYING
        sound(Cue.LEVEL)
    }

    val enemies = ArrayList<Enemy>()
    val shots = ArrayList<Shot>()
    val threats = ArrayList<Shot>()
    val drops = ArrayList<Drop>()
    val islands = ArrayList<Island>()
    val effects = ArrayList<Effect>()

    fun resize(newHeight: Float) {
        y = (y * newHeight / height).coerceIn(142f, newHeight - 78f)
        targetY = y
        height = newHeight
    }

    fun title() { phase = Phase.TITLE }
    fun help() { if (phase == Phase.TITLE) phase = Phase.HELP }
    fun pause() { if (phase == Phase.PLAYING || phase == Phase.UPGRADING) phase = Phase.PAUSED }
    fun resume() {
        if (phase == Phase.PAUSED) phase = if (canUpgrade) Phase.UPGRADING else Phase.PLAYING
    }

    fun start(quick: Boolean = false) {
        challenge = quick
        clearTime = 0f
        boss = null
        bosses = 0
        victory = 0f
        impact = 0f
        level = if (quick) 4 else 1
        ratePercent = 100
        powerPercent = 100
        combo = 0
        longest = 0
        chainTime = 0f
        levelFlash = 0f
        nextBoss = 20f
        wingFire = 0f
        lastHit = -1f
        ticks = 0
        scroll = 0f
        score = 0L
        kills = 0
        lives = 3
        shieldTicks = 0
        grace = 0f
        shock = 0f
        damage = 0f
        x = 180f
        y = height * .79f
        targetX = x
        targetY = y
        bank = 0f
        fire = 0f
        nextDrop = 1.6f
        dropIndex = 0
        nextFlight = 2.4f
        nextIsland = 210f
        islandIndex = 1
        group = 0
        enemies.clear()
        shots.clear()
        threats.clear()
        drops.clear()
        effects.clear()
        islands.clear()
        islands.add(Island(304f, 106f, 0))
        islands.add(Island(32f, height * .56f, 1))
        islands.add(Island(353f, height * .91f, 2))
        enemies.add(Enemy(Kind.TANK, 304f, 106f, cooldown = 2.2f))
        for (i in -1..1) enemies.add(Enemy(
            if (i == 0) Kind.ACE else Kind.SCOUT, 180f + i * 64,
            51f - abs(i) * 43, 78f, 1.25f + abs(i) * .55f, -16f))
        phase = Phase.PLAYING
        if (quick) enterBoss() else sound(Cue.START)
    }

    private fun enterBoss() {
        boss = Falcon(wave,formation,challenge)
        shots.clear()
        enemies.clear()
        threats.clear()
        drops.clear()
        nextDrop = time + 3f
        sound(Cue.WARNING)
    }

    private fun defeatBoss(f: Falcon) {
        boss = null
        bosses++
        clearTime = time
        threats.clear()
        if (challenge) drops.clear()
        award(Falcon.POINTS)
        // Stagger bursts across the wings, then detonate the core.
        for (side in -1..1 step 2) {
            effects.add(Effect(f.x+side*53,f.y-6,34f,delay=if (side<0) 0f else .09f))
            effects.add(Effect(f.x+side*28,f.y+9,45f,delay=if (side<0) .14f else .22f))
        }
        effects.add(Effect(f.x,f.y,68f,if (challenge) "" else "+${Falcon.POINTS}",.85f,.32f))
        sound(Cue.BOOM)
        impact = .55f
        victory = 2.3f
        nextBoss = time+24f
        nextFlight = time+2.5f
        nextDrop = time+3f
        if (!challenge) lives = min(MAX_LIVES,lives+1)
    }

    fun drag(dx: Float, dy: Float) {
        if (phase != Phase.PLAYING) return
        targetX = (targetX + dx * 1.12f).coerceIn(28f, 332f)
        targetY = (targetY + dy * 1.12f).coerceIn(142f, height - 78f)
    }

    private fun spawnFlight(difficulty: Float) {
        group++
        val count = if (group % 3 == 0) 3 else if (group % 4 == 0) 1 else 2
        val spacing = if (group % 2 == 0) 82f else 62f
        val margin = 56f + (count - 1) * spacing / 2
        val center = margin + rng.nextFloat() * (360 - 2 * margin)
        val sway = if (rng.nextBoolean()) 32f else -32f
        val speed = 86 + 64 * difficulty + rng.nextFloat() * 22
        for (i in 0 until count) {
            val offset = i - (count - 1) / 2f
            val kind = when {
                count == 1 || offset == 0f -> Kind.ACE
                (i + group) % 3 == 0 -> Kind.FIGHTER
                else -> Kind.SCOUT
            }
            val stagger = if (count == 2) i * 42f else abs(offset) * 38f
            enemies.add(Enemy(kind, center + offset * spacing, -25 - stagger,
                speed, 1.45f + .35f * i, sway, strength))
        }
    }

    private fun advanceWorld(dt: Float, difficulty: Float) {
        val drift = (40 + difficulty * 22) * dt
        scroll += drift
        for (i in islands.indices.reversed()) {
            val island = islands[i]
            island.y += drift
            if (island.y > height + 140) islands.removeAt(i)
        }
        if (scroll >= nextIsland) {
            val ix = if (islandIndex % 2 == 1) 58f + rng.nextFloat() * 36 else 268f + rng.nextFloat() * 38
            islands.add(Island(ix, -110f, islandIndex % 3))
            if (boss==null && victory==0f && time<nextBoss-4f) {
                enemies.add(Enemy(Kind.TANK, ix, -110f, cooldown = 1.2f, strength = strength))
            }
            islandIndex++
            nextIsland += 310f + rng.nextFloat() * 60
        }
        if (time>=nextBoss && boss==null) enterBoss()
        val f = boss
        f?.update(dt,height,x,threats,sound)
        if (time >= nextFlight && f==null && time < nextBoss-3f) {
            spawnFlight(difficulty)
            nextFlight += 2.32f - 1.15f * difficulty
        }
        if (time >= nextDrop && (boss!=null || time<nextBoss-7.5f)) {
            // The first three supplies teach the controls along a short, predictable route.
            val type = if (f != null) {
                if (lives < 3) Supply.LIFE else Supply.SHIELD
            } else Supply.entries[dropIndex % Supply.entries.size]
            val lane = when {
                challenge -> if (time<9) 82f else 278f
                f != null -> 58 + rng.nextFloat() * 244
                dropIndex==0 -> 180f
                dropIndex==1 -> 98f
                dropIndex==2 -> 242f
                else -> 58 + rng.nextFloat() * 244
            }
            drops.add(Drop(type, lane, -24f))
            if (f==null) dropIndex++
            nextDrop += if (f!=null) 7f else if (dropIndex<3) 4.5f else 6.4f
        }
        for (i in enemies.indices.reversed()) {
            val e = enemies[i]
            e.age += dt
            e.flash = max(0f, e.flash - dt)
            val tank = e.kind == Kind.TANK
            e.y += if (tank) drift else e.speed * dt
            if (e.y > height + 30f) { enemies.removeAt(i); continue }
            e.x = e.origin + sin(e.age * 1.85f) * e.sway
            if (tank) e.aim = atan2(x - e.x, y - e.y)
            if (e.y < 75f || e.y > height - 38f) continue
            e.cooldown -= dt
            if (e.cooldown <= 0f) {
                if (tank) {
                    val vx = sin(e.aim)
                    val vy = cos(e.aim)
                    if (hypot(x - e.x, y - e.y) > 34f) {
                        threats.add(Shot(e.x + 20 * vx, e.y + 20 * vy, vx * 142, vy * 142, 8f))
                        sound(Cue.CANNON)
                    }
                    e.cooldown = 3f - difficulty * .9f
                } else {
                    val speed = 198f + 80 * difficulty
                    threats.add(Shot(e.x, e.y + 14f, 0f, speed, 5f))
                    if (e.kind == Kind.ACE) {
                        for (side in intArrayOf(-1, 1))
                            threats.add(Shot(e.x, e.y + 14, 54f * side, speed * .96f, 5f))
                    }
                    e.cooldown = 2f - .5f * difficulty
                }
            }
        }
    }

    private fun award(points: Long) {
        score = addScore(score, points)
        kills++
        combo++
        longest = max(longest,combo)
        chainTime = 3f
        if (!earnedUpgrade && combo%5==0) sound(Cue.CHAIN)
    }

    private fun hitFeedback() {
        if (time-lastHit > .07f) {
            lastHit = time
            sound(Cue.HIT)
        }
    }

    private fun destroy(e: Enemy, credited: Boolean, noisy: Boolean = true) {
        val heavy = e.kind == Kind.TANK
        if (credited) award(e.kind.points)
        impact = max(impact, if (heavy) .26f else .105f)
        effects.add(Effect(e.x, e.y, if (heavy) 42f else 29f,
            if (credited) "+${e.kind.points}" else "", .72f))
        if (noisy) sound(if (heavy) Cue.BOOM else Cue.POP)
    }

    private fun playerFire(dt: Float) {
        if (boss?.active==false) { fire=0f; return }
        val shotPower = shotDamage
        fire -= dt
        if (fire <= 0f) {
            if (level==1) shots.add(Shot(x, y-24, 0f, -535f, 3f, damage = shotPower))
            else for (side in -1..1 step 2) {
                shots.add(Shot(x+side*9, y-21, 0f, -535f, 3f, damage = shotPower))
                if (level>=3) shots.add(Shot(x+side*18, y-15, side*132f, -510f, 2.5f, damage = shotPower))
            }
            sound(Cue.FIRE)
            fire += firePeriod
        }
        if (level>=4) {
            wingFire -= dt
            if (wingFire<=0f) {
                for (side in -1..1 step 2)
                    shots.add(Shot(wingX(side),wingY(side)-12,-side*28f,-560f,2.5f,true,shotPower))
                wingFire += wingPeriod
            }
        }
        for (i in shots.indices.reversed()) {
            val b = shots[i]
            b.y += b.vy * dt
            b.x += b.vx*dt
            if (b.y < -12 || b.x < -10 || b.x>370) { shots.removeAt(i); continue }
            val f = boss
            if (f!=null && f.overlaps(b.x,b.y,b.radius,6f)) {
                shots.removeAt(i)
                f.hit(b.damage)
                hitFeedback()
                effects.add(Effect(b.x,b.y,10f,duration=.16f))
                if (f.hp==0f) defeatBoss(f)
                continue
            }
            for (j in enemies.indices.reversed()) {
                val e = enemies[j]
                if (e.y < 0 || abs(e.x - b.x) > e.kind.halfW + b.radius ||
                    abs(e.y - b.y) > e.kind.halfH + 7) continue
                shots.removeAt(i)
                e.hp = remainingHp(e.hp, b.damage)
                if (e.hp == 0f) {
                    destroy(e, true)
                    enemies.removeAt(j)
                } else {
                    e.flash = .09f
                    effects.add(Effect(b.x, b.y - 6, 13f, duration = .18f))
                    hitFeedback()
                }
                break
            }
        }
    }

    private fun collect(dt: Float) {
        for (i in drops.indices.reversed()) {
            val d = drops[i]
            d.y += dt * height / 7.1f
            d.x = d.origin + sin(d.y * .019f) * 19
            if (d.y > height + 24) { drops.removeAt(i); continue }
            if (hypot(d.x - x, d.y - y) > 39) continue
            drops.removeAt(i)
            var message = d.type.label
            when (d.type) {
                Supply.SHIELD -> shieldTicks = 3 * HZ
                Supply.LIFE -> if (lives < MAX_LIVES) lives++ else message = "生命已满"
                Supply.BOMB -> {
                    shock = .5f
                    for (j in enemies.indices.reversed()) {
                        val e = enemies[j]
                        if (e.y + e.kind.halfH >= 0 && e.y - e.kind.halfH <= height) {
                            destroy(e, true, false)
                            enemies.removeAt(j)
                        }
                    }
                    threats.clear()
                    boss?.let { if (it.active) defeatBoss(it) }
                    sound(Cue.BOOM)
                }
            }
            effects.add(Effect(x.coerceIn(60f, 300f), y - 32, 0f, message, 1f))
            sound(Cue.PICKUP)
        }
    }

    // A narrow fuselage plus a shorter wing box avoids hits in the transparent corners.
    private fun touches(dx: Float, dy: Float, w: Float, h: Float) =
        (abs(dx) <= 8 + w && abs(dy) <= 17 + h) ||
            (abs(dx) <= 23 + w && abs(dy - 3) <= 6 + h)

    private fun hurt() {
        if (shield > 0 || grace > 0 || lives == 0) return
        lives--
        combo = 0
        chainTime = 0f
        damage = .32f
        grace = 1.6f
        effects.add(Effect(x, y, 32f))
        if (lives == 0) {
            phase = Phase.OVER
            sound(Cue.OVER)
        } else sound(Cue.HURT)
    }

    fun step() {
        if (phase != Phase.PLAYING) return
        val dt = DT
        ticks++
        if (victory>0) {
            val previous = victory
            victory = max(0f,victory-dt)
            if (previous>1.92f && victory<=1.92f) sound(Cue.VICTORY)
            if (challenge && victory==0f) { phase = Phase.WON; return }
        }
        levelFlash = max(0f,levelFlash-dt)
        impact = max(0f,impact-dt)
        chainTime = max(0f,chainTime-dt)
        if (chainTime==0f) combo = 0
        grace = max(0f, grace - dt)
        if (shieldTicks > 0) shieldTicks--
        shock = max(0f, shock - dt)
        damage = max(0f, damage - dt)
        for (i in effects.indices.reversed()) {
            val f = effects[i]
            f.age += dt
            if (f.age >= f.duration) effects.removeAt(i)
        }
        bank += (((targetX - x) / 27f).coerceIn(-1f, 1f) - bank) * .13f
        x += ((targetX - x) * .24f).coerceIn(-8f, 8f)
        y += ((targetY - y) * .24f).coerceIn(-8f, 8f)
        // Speed approaches a playable ceiling. Durability continues to rise.
        val pressure = time + bosses * 12f
        advanceWorld(dt, pressure / (pressure + 75f))
        if (victory==0f) playerFire(dt) else { shots.clear(); fire = 0f }
        collect(dt)
        val f = boss
        if (f!=null) {
            if (f.overlaps(x,y,14f,10f) ||
                (f.beam>0f && y+9>=f.y+Falcon.MUZZLE && abs(x-f.x)<Falcon.BEAM_RADIUS+23)) hurt()
        }
        for (i in threats.indices.reversed()) {
            val b = threats[i]
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (touches(b.x - x, b.y - y, b.radius, b.radius)) {
                threats.removeAt(i)
                hurt()
            } else if (b.y > height + 15 || b.y < -15 || b.x < -15 || b.x > 375)
                threats.removeAt(i)
        }
        for (i in enemies.indices.reversed()) {
            val e = enemies[i]
            if (touches(e.x - x, e.y - y, e.kind.halfW - 3, e.kind.halfH - 2)) {
                destroy(e, shield > 0, false)
                enemies.removeAt(i)
                hurt()
            }
        }
        // Finish resolving this tick before freezing; a fatal hit always takes priority.
        if (phase == Phase.PLAYING && canUpgrade) phase = Phase.UPGRADING
    }
}
