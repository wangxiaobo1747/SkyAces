package com.xiaobo.skyaces

import android.graphics.*
import kotlin.math.*

class Scene(private val art: Art, private val hud: Hud) {
    private val paint = Paint()
    private val falcon = FalconArt(art,hud)
    private val shine = RadialGradient(0f,0f,1f,0xc0ffed5d.toInt(),0x00ff8e27,Shader.TileMode.CLAMP)

    private fun glow(c: Canvas,x: Float,y: Float,size: Float) {
        c.save()
        c.translate(x,y)
        c.scale(size,size)
        paint.shader = shine
        paint.alpha = 255
        c.drawCircle(0f,0f,1f,paint)
        paint.shader = null
        c.restore()
    }

    private fun ring(c: Canvas,x: Float,y: Float,r: Float,color: Int,width: Float) {
        paint.color = color
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        c.drawCircle(x,y,r,paint)
        paint.style = Paint.Style.FILL
    }

    private fun enemy(c: Canvas,e: Enemy) {
        val tank = e.kind==Kind.TANK
        val tint = if (e.flash > .03f) 1 else 0
        val size = 48f + e.flash*46
        if (tank) {
            art.stamp(c,art.body,e.x+2,e.y+4,48f,48f,83,2)
            art.stamp(c,art.body,e.x,e.y,size,size,255,tint)
            c.save()
            c.rotate(-e.aim*57.29578f,e.x,e.y)
            art.stamp(c,art.turret,e.x,e.y,size,size,255,tint)
            if (e.cooldown < .55f && e.y > 75f) {
                glow(c,e.x,e.y+23,18f)
                art.stamp(c,art.bullet,e.x,e.y+23,11f)
            }
            c.restore()
            hud.rect(e.x-21,e.y-32,e.x+21,e.y-24,INK)
            hud.rect(e.x-19,e.y-30,e.x-19+38f*e.hp/e.maxHp,e.y-26,0xffff5b3c.toInt())
        } else {
            val b = art.planes[e.kind.ordinal]
            val w = (if (e.kind==Kind.ACE) 52f else 46f) + e.flash*58
            c.save()
            c.rotate(180 - cos(e.age*1.85f)*e.sway*.35f,e.x,e.y)
            art.stamp(c,b,e.x-6,e.y-12,w,w,85,2)
            art.stamp(c,b,e.x,e.y,w,w,255,tint)
            c.restore()
            if (e.hp < e.maxHp) {
                hud.rect(e.x-14,e.y-25,e.x+14,e.y-21,INK)
                hud.rect(e.x-13,e.y-24,e.x-13+26f*e.hp/e.maxHp,e.y-22,0xffffa13d.toInt())
            }
        }
    }

    private fun player(c: Canvas,g: Battle) {
        val x = g.x
        val y = g.y
        val t = g.time
        if (g.lives==0) return
        c.save()
        if (g.level>=4) {
            for (side in -1..1 step 2) {
                val a = g.wingX(side)
                val b = g.wingY(side)
                hud.rect(a-2,b+6,a+2,b+20,0x990aeaff.toInt())
                hud.rect(a-1,b+6,a+1,b+15,WHITE)
                art.stamp(c,art.player,a+4,b+7,30f,30f,85,2)
                art.stamp(c,art.player,a,b,30f)
                hud.rect(a-3,b-5,a+3,b,ICE)
            }
        }
        c.rotate(g.bank * 11,x,y)
        art.stamp(c,art.player,x+8,y+17,64f,64f,100,2)
        for (side in -1..1 step 2) {
            val a = x+side*19
            val len = 12f + sin(t*47+side)*5
            hud.rect(a-3,y+15,a+3,y+21+len,0x7c87ffff)
            hud.rect(a-2,y+15,a+2,y+17+len,WHITE)
            hud.rect(a-1,y+26+len,a+1,y+32+len,0x88ffffff.toInt())
        }
        val flicker = g.shield==0f && g.grace>0 && (t*12).toInt()%2==0
        val w = 64-abs(g.bank)*6
        art.stamp(c,art.player,x,y,w,64f,if (flicker) 125 else 255,if (g.damage>.23f) 1 else 0)
        if (!flicker && g.damage<=.23f) {
            hud.rect(x-4,y-10,x+4,y-2,0xff0c579e.toInt())
            hud.rect(x-3,y-10,x+3,y-4,0xff37dcff.toInt())
            hud.rect(x-3,y-10,x+1,y-8,WHITE)
            for (side in -1..1 step 2) {
                val motor = x + side*w*.30f
                val rotor = abs(sin(t*42))*6+2
                hud.rect(motor-rotor,y-14,motor+rotor,y-12,GOLD)
                hud.rect(motor-2,y-15,motor+2,y-11,WHITE)
            }
        }
        if (g.fire > g.firePeriod * .64f) {
            if (g.level==1) {
                glow(c,x,y-26,20f)
                art.stamp(c,art.flash[1],x,y-25,16f)
            } else for (s in -1..1 step 2) {
                glow(c,x+s*9,y-20,16f)
                art.stamp(c,art.flash[1],x+s*9,y-20,13f)
            }
        }
        c.restore()
        if (g.shield > 0) {
            val radius = 39 + sin(t*9)*2
            paint.color = 0x3814ffff
            c.drawCircle(x,y,radius,paint)
            ring(c,x,y,radius,0xff18edff.toInt(),4f)
            ring(c,x,y,radius-2,WHITE,1.5f)
            repeat(4) {
                val a = t*3+it*1.5708f
                val u = x+cos(a)*radius
                val v = y+sin(a)*radius
                hud.rect(u-2,v-2,u+3,v+3,WHITE)
            }
        }
    }

    private fun fx(c: Canvas,f: Effect, extraTime: Float) {
        val progress = (f.age + extraTime)/f.duration
        if (progress >= 1 || progress < 0) return
        val s = f.size
        val a = f.x
        val b = f.y
        if (s>0 && progress<.8f) {
            val r = sqrt(progress)*s*1.35f
            if (s>18) {
                // Hot core, expanding lobes and short streaks of debris.
                repeat(7) {
                    val angle = it*.8976f
                    val u = a+cos(angle)*r*.62f
                    val v = b+sin(angle)*r*.56f-10*progress
                    val d = s*(.35f-progress*.4f)
                    hud.rect(u-d,v-d,u+d,v+d,if (progress<.28f) 0xffff5022.toInt() else 0x66503b58)
                    if (progress<.42f) hud.rect(u-d*.7f,v-d*.7f,u+d*.7f,v+d*.7f,GOLD)
                }
                if (progress<.22f) {
                    val len = s*1.75f*(1-progress*4)
                    hud.rect(a-len,b-1,a+len,b+1,WHITE)
                }
            }
            glow(c,a,b,(1-progress)*s*1.7f)
            if (progress<.48f) {
                ring(c,a,b,r,0xaaffd857.toInt(),3f)
                art.stamp(c,art.flash[(progress*10).toInt()],a,b,s*1.8f)
            }
            repeat(if (s<18) 5 else 12) {
                val angle = it*2.4f
                val x = a+sin(angle)*r*(1+it%3*.18f)
                val y = b+cos(angle)*r*(1+it%3*.18f)+progress*progress*18
                val d = (1-progress)*s*.14f
                hud.rect(x-d,y-d,x+d,y+d,when (it%3) {
                    0 -> WHITE
                    1 -> GOLD
                    else -> 0xffff6727.toInt()
                })
            }
        }
        if (f.message.isNotEmpty()) hud.label(f.message,a,max(hud.top+65,b-12-30*sqrt(progress)),
            if (s==0f) 18f else 14f,if (s==0f) ICE else GOLD,4f)
    }

    fun draw(c: Canvas, g: Battle) {
        hud.begin(c)
        if (g.phase!=Phase.TITLE && g.phase!=Phase.HELP) {
            c.save()
            val shake = if (g.phase==Phase.PLAYING) max(max(g.damage*13,g.shock*7),g.impact*8) else 0f
            if (shake>0) {
                c.scale(1.03f,1.03f,180f,g.height/2)
                c.translate(sin(g.time*143)*shake,cos(g.time*172)*shake)
            }
            art.sea(c,g)
            val boss = g.boss
            if (boss!=null) {
                c.drawColor(if (boss.rage) 0x6f390d4f else 0x55140752)
                falcon.draw(c,boss,g)
            }
            for (i in g.enemies.indices) enemy(c,g.enemies[i])
            for (i in g.shots.indices) {
                val b = g.shots[i]
                if (b.damage > g.baseDamage) {
                    val tail = min(16f, 6f + 4f * b.damage)
                    hud.rect(b.x-1.5f,b.y,b.x+1.5f,b.y+tail,0xbaffaa25.toInt())
                }
                if (b.wing) {
                    hud.rect(b.x-2,b.y-5,b.x+2,b.y+8,0xff1ae7ff.toInt())
                    hud.rect(b.x-1,b.y-5,b.x+1,b.y+3,WHITE)
                } else if (b.vx==0f) {
                    glow(c,b.x,b.y,if (g.level==1) 13f else 9f)
                    art.stamp(c,art.bolt,b.x,b.y,if (g.level==1) 16f else 13f)
                } else {
                    c.save()
                    c.rotate(if (b.vx<0) -14.5f else 14.5f,b.x,b.y)
                    art.stamp(c,art.bolt,b.x,b.y,11f,11f,215)
                    c.restore()
                }
            }
            for (i in g.drops.indices) {
                val d = g.drops[i]
                val r = 20+sin(g.time*6)*2
                paint.color = 0xd90a2c60.toInt()
                c.drawCircle(d.x,d.y,r,paint)
                ring(c,d.x,d.y,r,GOLD,2f)
                art.stamp(c,art.drops[d.type.ordinal],d.x,d.y,30f)
                art.stamp(c,art.flash[1],d.x+14,d.y-14,10+sin(g.time*10)*4)
            }
            player(c,g)
            for (i in g.threats.indices) {
                val s = g.threats[i]
                val r = s.radius
                paint.color = 0xff701941.toInt()
                c.drawCircle(s.x,s.y,r+2,paint)
                art.stamp(c,art.bullet,s.x,s.y,2.45f*r)
                if (r>6) ring(c,s.x,s.y,r+2,GOLD,1.5f)
            }
            for (i in g.effects.indices) fx(c,g.effects[i],hud.endTime)
            if (g.levelFlash>.75f) {
                val p = (1.25f-g.levelFlash)*2
                ring(c,g.x,g.y,30+60*p,ICE,3f*(1-p))
                repeat(12) {
                    val a = .5236f*it
                    val u = g.x+cos(a)*(30+42*p)
                    val v = g.y+sin(a)*(30+42*p)-22*p
                    art.stamp(c,art.flash[1],u,v,10*(1-p))
                }
            }
            if (g.shock>0 && g.phase==Phase.PLAYING) {
                ring(c,g.x,g.y,(.5f-g.shock)*g.height*2.3f,0xd2fff396.toInt(),9f)
                c.drawARGB((g.shock*290).toInt(),255,248,207)
            } else if (g.damage>0 && g.lives>0 && g.phase==Phase.PLAYING) c.drawARGB((g.damage*215).toInt(),255,36,44)
            c.restore()
        }
        hud.draw(g)
    }
}
