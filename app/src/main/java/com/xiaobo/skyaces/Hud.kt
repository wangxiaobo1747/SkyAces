package com.xiaobo.skyaces

import android.graphics.*
import kotlin.math.*

enum class Action { SOUND, HAPTICS, DUEL, START, HELP, BACK, PAUSE, RESUME, RETRY, HOME, RATE, POWER }

class Hud(private val art: Art) {
    private val fill = Paint()
    private val type = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        isFakeBoldText = true
        strokeJoin = Paint.Join.ROUND
    }
    private val dark = 0xff0b3265.toInt()
    private val cyan = 0xff56dfff.toInt()
    private val blue = 0xff0969bc.toInt()
    private val buttons = mutableMapOf<Action,RectF>()
    private var active = mutableSetOf<Action>()
    var pressed: Action? = null
    var top = 38f
    var sound = true
    var haptics = true
    var best = 0L
    var fastest = 0
    private val power = listOf("单发","双排","散射","僚机")
    private val lightning = listOf("000011110","000111100","001111000","011110000","111111111","000011110","000111100","000111000","001100000","001000000")
    private val flame = listOf("000001000","000011000","000111000","010111010","011111110","111121111","111222111","112222211","011222110","001111100")
    private val timer = listOf("0011100","0001000","0111110","1001001","1001101","1000001","0111110")
    private val skull = listOf("001111100","011111110","111111111","100111001","100111001","011101110","001111100","001010100")
    private val phone = listOf("00011111000","01010001010","10010001001","10010001001","10010001001","01010101010","00011111000")
    var record = false
    var clock = 0f
    var endTime = 0f
    var showHint = false
    private val play = listOf("10000","11000","11110","11111","11110","11000","10000")
    private val pause = List(6) { "11011" }
    private val speaker = listOf("000100010","001101001","111100101","111100101","111100101","001101001","000100010")
    private val mute = listOf("000100000","001100000","111100101","111100010","111100101","001100000","000100000")
    private val cup = listOf("011111110","111111111","101111101","101111101","011111110","000111000","000010000","001111100","011111110")
    private val book = listOf("111101111","100111001","100010001","100010001","100010001","111111111","000010000")
    private val heart = listOf("01100110","12211221","12111111","11111111","01111110","00111100","00011000")
    private val digits = intArrayOf(0x6999996,0x2622227,0x691248f,0xe11611e,0x1359f11,0xf88e11e,0x688e996,0xf112244,0x6996996,0x6997116)
    private lateinit var c: Canvas

    fun hit(x: Float, y: Float): Action? = active.firstOrNull { buttons[it]!!.contains(x,y) }

    fun rect(l: Float,t: Float,r: Float,b: Float,color: Int) {
        fill.color = color
        c.drawRect(l,t,r,b,fill)
    }

    // Each tier is clipped at the corners to form a stepped arcade silhouette.
    private fun panel(x: Float,y: Float,w: Float,h: Float,color: Int,corner: Float = 6f) {
        val l = x-w/2
        val t = y-h/2
        val a = corner/2
        rect(l+corner,t,l+w-corner,t+h,color)
        rect(l+a,t+a,l+w-a,t+h-a,color)
        rect(l,t+corner,l+w,t+h-corner,color)
    }

    private fun plate(x: Float,y: Float,w: Float,h: Float) {
        panel(x,y+2,w,h,INK)
        panel(x,y-1,w,h,INK)
        panel(x,y-1,w-4,h-4,cyan,4f)
        panel(x,y-1,w-8,h-8,dark,3f)
    }

    fun label(s: String,x: Float,y: Float,sz: Float,color: Int=WHITE,outline: Float=0f) {
        type.textSize = sz
        val base = y - (type.ascent()+type.descent())*.5f
        if (outline>0) {
            type.style = Paint.Style.STROKE
            type.strokeWidth = outline
            type.color = INK
            c.drawText(s,x,base+1,type)
        }
        type.style = Paint.Style.FILL
        type.color = color
        c.drawText(s,x,base,type)
    }

    private fun icon(map: List<String>,x: Float,y: Float,size: Float,color: Int) {
        val left = x - map[0].length*size/2
        val t = y - map.size*size/2
        for (i in map.indices) for (j in map[i].indices) {
            val part = map[i][j]
            if (part != '0') rect(left+j*size,t+i*size,left+(j+1)*size,t+(i+1)*size,
                if (part=='2') 0xffffbbae.toInt() else color)
        }
    }

    private var cachedScore = -1L
    private var scoreText = ""

    // Pixel digits, punctuation and the Chinese suffix share one centered baseline.
    private fun number(value: Long, x: Float, y: Float, scale: Float, maxWidth: Float, color: Int = WHITE) {
        if (value != cachedScore) {
            scoreText = formatScore(value)
            cachedScore = value
        }
        val text = scoreText
        val hasUnit = !text.last().isDigit()
        val end = if (hasUnit) text.lastIndex else text.length
        val width = end * 5 - 1 - (if ('.' in text) 2 else 0) + (if (hasUnit) 9 else 0)
        val s = min(scale, maxWidth / width)
        var left = x - width * s / 2
        val top = y - 3.5f * s
        for (k in 0 until end) {
            if (text[k] == '.') {
                rect(left,top+5*s,left+2*s,top+7*s,color)
                left += 3*s
                continue
            }
            val digit = digits[text[k] - '0']
            for (i in 0..6) for (j in 0..3) {
                if (digit and (1 shl (27 - 4*i - j)) != 0)
                    rect(left+j*s,top+i*s,left+(j+1)*s,top+(i+1)*s,color)
            }
            left += 5*s
        }
        if (hasUnit) {
            val unit = if (text.last() == '万') "万" else "亿"
            label(unit,left+4.5f*s,y,7f*s,if (color == GOLD) GOLD else ICE)
        }
    }

    private fun register(action: Action,x: Float,y: Float,w: Float,h: Float): Float {
        active.add(action)
        val bounds = buttons.getOrPut(action) { RectF() }
        val halfHeight = max(h/2+3,22f)
        bounds.set(x-w/2-4,y-halfHeight,x+w/2+4,y+halfHeight)
        return if (pressed==action) 3f else 0f
    }

    private fun small(action: Action, x: Float,y: Float) {
        val cy = y+register(action,x,y,38f,38f)
        plate(x,cy,38f,38f)
        if (action == Action.PAUSE) icon(pause,x,cy-1,3f,WHITE)
        else if (action==Action.HAPTICS) {
            icon(phone,x,cy-1,2.1f,if (haptics) WHITE else ICE)
            if (!haptics) for (i in -9..9) rect(x+i-1,cy-i-2,x+i+2,cy-i+1,0xffff7067.toInt())
        }
        else icon(if (sound) speaker else mute,x,cy-1,2.4f,WHITE)
    }

    private fun button(action: Action,s: String,y: Float,primary: Boolean,w: Float = 214f) {
        val h = if (primary) 54f else 42f
        val offset = register(action,180f,y,w,h)
        val cy = y+offset
        val l = 180-w/2
        panel(180f,y+5,w,h,INK,9f)
        panel(180f,cy,w,h,INK,9f)
        panel(180f,cy,w-6,h-6,if (primary) 0xffea6907.toInt() else 0xff07468d.toInt())
        panel(180f,cy-3,w-6,h-12,if (primary) 0xfffff7ad.toInt() else cyan)
        panel(180f,cy-1,w-10,h-16,if (primary) GOLD else blue,4f)
        rect(l+5,cy+1,360-l-5,cy+h/2-12,if (primary) 0xffffb522.toInt() else 0xff095ba9.toInt())
        if (primary) {
            rect(l+12,cy-21,l+36,cy-18,WHITE)
            rect(l+9,cy-18,l+15,cy-15,WHITE)
            icon(play,124f,cy-1,3f,0xfffff6a1.toInt())
            icon(play,124f,cy-3,3f,INK)
            label(s,194f,cy-1,23f,0xffffef92.toInt())
            label(s,194f,cy-3,23f,INK)
        } else {
            label(s,180f,cy-2,16f,WHITE,2f)
        }
    }

    private fun glint(x: Float,y: Float,s: Float) {
        if (s<=0) return
        rect(x-s,y-1,x+s,y+1,WHITE)
        rect(x-1,y-s*1.4f,x+1,y+s*1.4f,WHITE)
        rect(x-s*.41f,y-s*.4f,x+s*.41f,y+s*.4f,WHITE)
    }

    private fun title(h: Float) {
        art.stamp(c,art.cover,180f,h/2,360f,h)
        glint(89f,h*.168f,7f*sin(clock*2.8f))
        glint(294f,h*.374f,6f*sin(clock*2.8f+2f))
        glint(169f,h*.48f,6f*sin(clock*2.8f+4f))
        repeat(9) {
            glint((it*67+11)%348f,h*(.71f+.026f*it),3f*sin(clock*3+it*4f))
        }
        plate(73f,top,116f,36f)
        icon(cup,34f,top-1,2f,GOLD)
        number(best,87f,top-1,2.35f,72f)
        small(Action.HAPTICS,278f,top)
        small(Action.SOUND,326f,top)
        val mainY = min(h*.775f,h-116)
        button(Action.START,"开始游戏",mainY,true,220f)
        val gap = (h*.106f).coerceIn(66f,86f)
        for (i in 0..1) {
            val duel = i==1
            val x = if (duel) 252f else 108f
            val y = mainY+gap+register(if (duel) Action.DUEL else Action.HELP,x,mainY+gap,132f,42f)
            panel(x,y+4,132f,42f,INK)
            panel(x,y,132f,42f,INK)
            panel(x,y,127f,37f,if (duel) 0xffffa157.toInt() else cyan,4f)
            panel(x,y+1,123f,31f,if (duel) 0xffad274d.toInt() else blue,4f)
            rect(x-60,y,x+60,y+13,if (duel) 0xff8d1642.toInt() else 0xff094d9a.toInt())
            icon(if (duel) skull else book,x-42,y-1,2f,if (duel) GOLD else WHITE)
            label(if (duel) "首领挑战" else "飞行手册",x+13,y-1,16f,WHITE,2f)
        }
        val shift = 4*sin(clock*4)
        for (side in intArrayOf(-1,1)) {
            for (i in 0..1) {
                val x = 180 + side*(128+shift+10*i)
                for (j in -3..3) {
                    val a = x+side*abs(j)*2
                    rect(a,mainY+3*j-3,a+5,mainY+3*j,if (i==0) WHITE else ICE)
                }
            }
        }
    }

    private fun dialog(y: Float, h: Float, title: String) {
        c.drawColor(0x99031334.toInt())
        panel(180f,y+5,304f,h+2,INK,12f)
        panel(180f,y,304f,h,INK,12f)
        panel(180f,y,298f,h-6,cyan,10f)
        panel(180f,y,292f,h-12,dark,8f)
        val ty = y-h/2+39
        for (side in intArrayOf(-1,1)) for (i in 0..2) {
            val x = 180f+side*(88+9*i)
            rect(x-3,ty-5+i,x+3,ty+5-i,if (i==0) GOLD else cyan)
        }
        label(title,180f,ty,25f,GOLD,5f)
        rect(52f,ty+26,308f,ty+28,0xff216197.toInt())
    }

    private fun help(h: Float) {
        val y = h*.5f
        dialog(y,528f,"飞行手册")
        c.save()
        c.translate(0f,-43f)
        art.stamp(c,art.player,86f,y-112,56f)
        label("任意位置拖动战机",209f,y-122,16f)
        label("自动开火，避开敌机和红弹",210f,y-98,12f,ICE)
        rect(54f,y-72,306f,y-70,0xff216197.toInt())
        for (i in 0..2) {
            val line = y-37+50*i
            art.stamp(c,art.drops[i],82f,line,32f)
            label(listOf("护盾","生命","炸弹")[i],132f,line,16f,GOLD)
            label(listOf("无敌 3 秒","增加 1 点，上限 5 点","清除全屏敌人和敌弹")[i],227f,line,13f)
        }
        rect(54f,y+95,306f,y+97,0xff216197.toInt())
        label("击落敌机 +100～200   ·   摧毁坦克 +500",180f,y+122,13f,ICE)
        c.restore()
        val milestones = (1..3).joinToString("、") { Battle.threshold(it).toString() }
        label("击毁 ${milestones} 个，之后每 ${Battle.KILLS_PER_LEVEL} 个升级",180f,y+109,13f,GOLD)
        label("升级选攻速或伤害，逐步解锁双僚机",180f,y+133,13f)
        label("敌军持续强化，首领半血后注意躲光束",180f,y+166,13f,ICE)
        button(Action.BACK,"返回首页",y+215,true)
    }

    private fun upgradeCard(g: Battle, rapid: Boolean, y: Float) {
        val x = if (rapid) 107f else 253f
        val current = if (rapid) g.ratePercent else g.powerPercent
        val full = rapid && current >= Battle.MAX_RATE
        val ink = if (full) 0xff466080.toInt() else if (rapid) 0xff055da6.toInt() else 0xffa13d28.toInt()
        val edge = if (full) 0xffa2b8d1.toInt() else if (rapid) cyan else 0xffffab49.toInt()
        val light = if (rapid) ICE else 0xffffe48a.toInt()
        val action = if (rapid) Action.RATE else Action.POWER
        val cy = if (full) y else y + register(action,x,y,132f,191f)
        panel(x,y+5,134f,193f,INK,10f)
        panel(x,cy,134f,193f,INK,10f)
        panel(x,cy,130f,189f,edge,9f)
        panel(x,cy,125f,184f,ink,7f)
        panel(x,cy+20,125f,144f,0xff102d56.toInt(),6f)
        label(if (rapid) "提升攻速" else "提升伤害",x,cy-72,17f,WHITE,2f)
        panel(x,cy-32,54f,54f,edge,15f)
        panel(x,cy-32,49f,49f,ink,14f)
        icon(if (rapid) lightning else flame,x,cy-32,3.2f,light)
        if (!full) {
            glint(x-32,cy-19,3f)
            glint(x+29,cy-45,4f)
        }
        label(if (full) "已满级" else "+${Battle.BONUS_PERCENT}%",x,cy+13,22f,light,3f)
        label(if (rapid) "主机与僚机射速" else "每发子弹威力",x,cy+38,12f)
        panel(x,cy+67,111f,29f,edge,5f)
        label(if (full) "上限 $current%" else "$current% › ${current+Battle.BONUS_PERCENT}%",
            x,cy+66,if (current>=975) 12f else 14f,INK)
    }

    private fun upgrades(g: Battle) {
        val y = g.height/2
        val next = g.level+1
        dialog(y,392f,"战机升级")
        art.stamp(c,art.player,180f,y-102,48f)
        label("LV.${g.level}",113f,y-100,17f,ICE)
        label("LV.$next",247f,y-100,19f,GOLD)
        val bonus = when (next) {
            2 -> "同步解锁双排射击"
            3 -> "同步解锁扇形散射"
            4 -> "同步解锁双僚机"
            else -> "第 ${g.wave} 波   ·   敌军耐久 ${g.enemyPercent}%"
        }
        label(bonus,180f,y-64,14f,GOLD)
        upgradeCard(g,true,y+48)
        upgradeCard(g,false,y+48)
        label("战斗已暂停   ·   选择一项继续",180f,y+169,13f,ICE)
    }

    private fun stats(game: Battle) {
        plate(78f,top,126f,40f)
        if (game.challenge) {
            val tenths = ((if (game.clearTime>0) game.clearTime else game.time)*10).roundToInt()
            icon(timer,38f,top-1,2.6f,GOLD)
            label("${tenths/10}.${tenths%10} s",91f,top-1,18f)
        } else number(game.score,78f,top-1,3f,108f)
        plate(223f,top,146f,40f)
        for (i in 0 until game.lives) {
            val x = 223 + (i - (game.lives-1)*.5f)*25
            icon(heart,x,top+1,2.5f,0xffa62846.toInt())
            icon(heart,x,top-1,2.5f,0xffff414d.toInt())
        }
        small(Action.PAUSE,326f,top)
        val f = game.boss
        if (f!=null) {
            val v = top+43
            val accent = if (f.rage) 0xffff9732.toInt() else 0xffff435d.toInt()
            panel(180f,v,330f,27f,INK)
            icon(skull,31f,v,1.7f,accent)
            label(if (f.rage) "赤隼 II" else "赤隼 I",65f,v,12f,WHITE)
            rect(93f,v-5,299f,v+5,0xff531d48.toInt())
            rect(93f,v-5,93f+206*f.trail,v+5,WHITE)
            val ratio = f.hp/f.health
            rect(93f,v-5,93f+206*ratio,v+5,accent)
            rect(93f,v-5,93f+206*ratio,v-2,0x66ffffff)
            for (i in 1..9) rect(93f+i*20.6f,v-5,94f+i*20.6f,v+5,INK)
            label("${ceil(100*ratio).toInt()}%",321f,v,11f)
            if (f.age<1.55f) {
                val cy = game.height*.435f
                panel(180f,cy,274f,62f,INK)
                panel(180f,cy,268f,56f,0xffaa1c47.toInt())
                for (i in 0..9) for (sign in -1..1 step 2) {
                    val l = 63+i*25f
                    rect(l,cy+sign*23-2,l+10,cy+sign*23+2,GOLD)
                }
                icon(skull,99f,cy,2.5f,GOLD)
                label("首领来袭 · 赤隼",201f,cy,19f,WHITE,3f)
            }
        } else if (!game.challenge) {
            panel(83f,top+39,136f,22f,0xcd081d48.toInt())
            label("第${game.wave}波  敌方耐久${game.enemyPercent}%",83f,top+39,11f,ICE)
            if (game.combo>=2) {
                label("${game.combo} 连击",294f,top+40,17f,GOLD,4f)
                rect(261f,top+54,327f,top+57,INK)
                rect(261f,top+54,261+22*game.chainTime,top+57,GOLD)
            }
        }
        val base = game.height-25
        if (game.challenge) {
            panel(79f,base,128f,27f,INK)
            label("LV.4   双僚机",79f,base,13f,GOLD)
        } else {
            panel(180f,base,330f,32f,INK)
            label("LV.${game.level}  ${power[game.formation-1]}",63f,base-3,12f,GOLD)
            val progress = (game.kills-game.previousLevel).toFloat()/(game.nextLevel-game.previousLevel)
            rect(27f,base+7,101f,base+10,0xff3b507f.toInt())
            rect(27f,base+7,27+74*progress.coerceIn(0f,1f),base+10,GOLD)
            icon(lightning,121f,base,1.45f,cyan)
            label("攻速 ${game.ratePercent}%",173f,base,12f,ICE)
            icon(flame,233f,base,1.45f,GOLD)
            label("伤害 ${game.powerPercent}%",286f,base,12f,GOLD)
            if (game.levelFlash>0) {
                val msg = if (game.level<=4) "${power[game.level-1]}已解锁" else "战机已强化"
                panel(180f,base-42,178f,27f,INK)
                label("LV.${game.level}   $msg",180f,base-42,14f,GOLD)
                glint(253f,base-48,4+3*sin(game.time*14))
            }
        }
        if (game.victory in .2f..1.9f) {
            val v = game.height*.43f
            plate(180f,v,220f,45f)
            label(if (game.challenge) "赤隼击破！" else "赤隼击破   +3000",180f,v-1,20f,GOLD,3f)
        }
        if (showHint && game.time < 3f && game.level==1) {
            label("‹‹   拖动战机  ·  自动射击   ››",180f,game.height-66,15f,WHITE,4f)
        }
        if (game.shield > 0 && game.phase == Phase.PLAYING) {
            val tenth = ceil(game.shield * 10f - .0001f).toInt()
            val sx = if (game.challenge) 260f else if (f == null) 205f else 63f
            val sy = if (game.challenge) base else if (f == null) top+39 else top+73
            panel(sx,sy,96f,22f,0xe1081d48.toInt())
            art.stamp(c,art.drops[0],sx-36,sy,18f)
            rect(sx-24,sy-2,sx+11,sy+3,0xff3b507f.toInt())
            rect(sx-24,sy-2,sx-24+35*game.shield/3,sy+3,ICE)
            label("${tenth/10}.${tenth%10}s",sx+29,sy,11f,WHITE)
        }
    }

    fun begin(canvas: Canvas) { c = canvas; active.clear() }

    fun draw(game: Battle) {
        val h = game.height
        val y = h/2
        when (game.phase) {
            Phase.TITLE -> title(h)
            Phase.HELP -> {
                art.stamp(c,art.cover,180f,y,360f,h)
                help(h)
            }
            Phase.PLAYING -> stats(game)
            Phase.UPGRADING -> upgrades(game)
            Phase.PAUSED, Phase.OVER, Phase.WON -> {
                val win = game.phase==Phase.WON
                val over = game.phase!=Phase.PAUSED
                if (!win && over && endTime < .55f) return
                dialog(y,414f,if (win) "挑战成功" else if (over) "飞行结束" else "暂停飞行")
                if (!over) {
                    small(Action.SOUND,326f,top)
                    small(Action.HAPTICS,278f,top)
                }
                if (game.challenge) {
                    label(if (win && record) "最快纪录！" else "首领挑战",180f,y-108,16f,ICE)
                    val secs = ((if (game.clearTime>0) game.clearTime else game.time)*10).roundToInt()
                    label("${secs/10}.${secs%10} 秒",180f,y-69,29f,GOLD)
                    if (win) {
                        icon(cup,180f,y-28,2.4f,GOLD)
                        for (s in -1..1 step 2) {
                            glint(180+s*29f,y-28,5f)
                            glint(180+s*46f,y-28,3f)
                        }
                    } else label(if (fastest==0) "双僚机出战  ·  击破赤隼" else
                        "最快击破  ${fastest/10}.${fastest%10} 秒",180f,y-29,15f)
                    label(if (win) "剩余生命  ${game.lives}" else "首领剩余耐久  ${game.boss?.hp?.toInt() ?: 0}",180f,y+1,14f,ICE)
                    if (win) label("最快击破  ${fastest/10}.${fastest%10} 秒",180f,y+24,13f,ICE)
                } else {
                    val title = if (over && record) "新纪录！" else if (over) "最终得分" else "当前得分"
                    val detail = if (game.score >= WAN) "$title  ·  ${game.score} 分" else title
                    label(detail,180f,y-106,if (detail.length > 23) 12f else 15f,ICE)
                    number(game.score,180f,y-70,5f,240f,GOLD)
                    icon(cup,126f,y-25,2f,GOLD)
                    number(best,195f,y-25,2.6f,102f)
                    label("LV.${game.level}    攻速 ${game.ratePercent}%    伤害 ${game.powerPercent}%",180f,y,13f,GOLD)
                    label("击毁 ${game.kills}    ·    飞行 ${game.time.toInt()} 秒",180f,y+19,13f,WHITE)
                    label("最佳连击 ${game.longest}    ·    击败首领 ${game.bosses}",180f,y+36,12f,ICE)
                }
                if (over) {
                    button(Action.RETRY,"再来一局",y+79,true)
                    button(Action.HOME,"返回首页",y+147,false)
                } else {
                    button(Action.RESUME,"继续飞行",y+79,true)
                    val retryY = y+147+register(Action.RETRY,134f,y+147,120f,40f)
                    plate(134f,retryY,120f,40f)
                    label("重新开始",134f,retryY-1,15f)
                    val backY = y+147+register(Action.HOME,248f,y+147,80f,40f)
                    plate(248f,backY,80f,40f)
                    label("首页",248f,backY-1,15f)
                }
            }
        }
    }
}
