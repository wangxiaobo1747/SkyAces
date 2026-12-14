package com.xiaobo.skyaces

import android.graphics.*
import kotlin.math.*

/** Draw one half on a fixed pixel grid, reflect it, then add the canopy and power core. */
private fun makeFalcon(rage: Boolean): Bitmap {
    val b = Bitmap.createBitmap(84,50,Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val p = Paint(0)
    val navy = 0x101633
    val iron = 0x29325b
    val slate = 0x53608a
    val steel = 0xa6bad8
    val red = if (rage) 0xff7125 else 0xea3445
    val wine = if (rage) 0xd33a26 else 0xa2193d
    val orange = if (rage) 0xffc629 else 0xff7950
    val gold = 0xffc630
    val light = 0xfff1b3
    val lens = if (rage) 0xff3261 else 0x24efff
    fun box(x: Int,y: Int,w: Int,h: Int,color: Int) {
        p.color = color or -0x1000000
        c.drawRect(x.toFloat(),y.toFloat(),x+w.toFloat(),y+h.toFloat(),p)
    }
    fun hull(x: Int,y: Int,w: Int,h: Int,color: Int) {
        box(x+2,y,w-4,h,color)
        box(x+1,y+1,w-2,h-2,color)
        box(x,y+2,w,h-4,color)
    }
    repeat(2) {
        c.save()
        if (it==1) c.scale(-1f,1f,42f,0f)
        // Swept wing, scarlet leading edge, chevrons and wingtip light.
        for (i in 0..37) {
            val x = i+2
            val top = 8+i/4
            val bottom = 15+i/2
            box(x,top,1,bottom-top,navy)
            if (i>1) {
                box(x,top+2,1,bottom-top-4,slate)
                box(x,top+3,1,bottom-top-6,iron)
                box(x,bottom-5,1,3,wine)
                box(x,bottom-5,1,2,red)
                if (i>5) box(x,bottom-3,1,1,orange)
            }
        }
        hull(3,4,7,17,navy)
        box(5,6,3,11,red)
        box(5,7,1,7,orange)
        box(5,17,3,2,gold)
        for (i in 0..3) {
            box(11+i,13+i/2,1,4,if (i<2) steel else 0xfafaff)
            box(12+i,19+i/2,1,1,gold)
        }
        // Turbine housings with layered armour, cooling fins and gold intake rings.
        hull(15,5,15,32,navy)
        hull(17,7,11,27,slate)
        hull(18,7,9,25,iron)
        for (k in 0..2) box(19,8+2*k,7,1,steel)
        hull(16,14,13,17,wine)
        hull(17,14,10,14,red)
        box(18,16,2,9,orange)
        box(20,14,6,1,0xffb78a)
        box(18,21,9,3,0xfff6df)
        box(18,24,9,1,steel)
        hull(17,26,11,10,navy)
        hull(18,27,9,8,gold)
        hull(19,28,7,6,iron)
        box(21,30,3,3,light)
        box(21,34,3,3,navy)
        // Rear fins and inset armour.
        hull(29,1,6,21,navy)
        box(31,3,2,14,red)
        box(31,6,2,2,light)
        hull(28,17,10,16,navy)
        box(30,19,6,10,slate)
        for (j in 0..2) box(30,21+j*3,5,2,iron)
        c.restore()
    }
    hull(35,3,14,43,navy)
    hull(32,14,20,24,navy)
    hull(37,5,10,37,wine)
    hull(38,6,8,33,red)
    hull(34,15,16,21,red)
    hull(36,12,12,11,iron)
    hull(37,13,10,8,0x1471a5)
    box(38,15,8,4,lens)
    box(39,14,4,2,0xffffff)
    box(37,22,10,1,orange)
    hull(35,24,14,13,navy)
    hull(36,25,12,11,gold)
    hull(37,26,10,9,wine)
    hull(38,27,8,7,lens)
    box(40,28,4,5,0xffffff)
    box(38,30,8,1,0xffffff)
    box(38,37,8,3,orange)
    box(39,40,6,3,steel)
    box(40,40,4,4,iron)
    box(40,44,4,2,gold)
    return b
}

class FalconArt(private val art: Art, private val hud: Hud) {
    private val normal = makeFalcon(false)
    private val enraged = makeFalcon(true)

    fun draw(c: Canvas,f: Falcon,g: Battle) {
        val b = if (f.rage) enraged else normal
        val x = f.x
        val y = f.y
        val t = g.time
        val muzzle = y+Falcon.MUZZLE
        art.stamp(c,b,x+10,y+19,168f,100f,112,2)
        for (side in -1..1 step 2) {
            val a = x+side*39
            val h = 19+7*sin(t*32+side)
            hud.rect(a-6,y-34-h,a+6,y-32,0x77ffc145)
            hud.rect(a-4,y-31-h,a+4,y-32,0xffffad22.toInt())
            hud.rect(a-2,y-26-h,a+2,y-32,WHITE)
            hud.rect(a-1,y-42-h,a+1,y-37-h,GOLD)
        }
        art.stamp(c,b,x,y,168f,100f)
        if (f.flash>0) art.stamp(c,b,x,y,168f,100f,(f.flash*2100).toInt(),1)
        val pulse = 1+sin(t*9)
        art.stamp(c,art.flash[1],x,y+10,14+8*pulse,14+8*pulse,180)
        if (f.charge>0) {
            val r = Falcon.BEAM_RADIUS
            hud.rect(x-r,muzzle,x+r,g.height,0x88ff2442.toInt())
            for (s in -1..1 step 2) {
                val at = x+s*r
                var line = muzzle + t*95%20
                while (line<g.height) {
                    hud.rect(at-1,line,at+1,line+11,GOLD)
                    line += 20
                }
            }
            val size = 14f+(1.05f-f.charge)*28f
            art.stamp(c,art.flash[0],x,muzzle,size)
            hud.label("!",x,muzzle+44,24f,GOLD,5f)
        } else if (f.beam>0) {
            val r = Falcon.BEAM_RADIUS
            hud.rect(x-r-6,muzzle,x+r+6,g.height,0x66ff3659)
            hud.rect(x-r,muzzle,x+r,g.height,0xfffc1545.toInt())
            hud.rect(x-8,muzzle,x+8,g.height,GOLD)
            val core = 4+2*sin(86*t)
            hud.rect(x-core,muzzle,x+core,g.height,WHITE)
            art.stamp(c,art.flash[1],x,muzzle,44f)
            repeat(16) {
                val a = x+(if (it%2==0) 1 else -1)*(14+it%5)
                val v = muzzle + (it*97+t*480)%(g.height-muzzle)
                hud.rect(a,v,a+2,v+8,WHITE)
            }
        }
    }
}
