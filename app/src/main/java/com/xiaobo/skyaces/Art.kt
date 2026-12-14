package com.xiaobo.skyaces

import android.content.res.AssetManager
import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

const val INK = 0xff081d48.toInt()
const val GOLD = 0xffffd440.toInt()
const val ICE = 0xffa1f5ff.toInt()
const val WHITE = -1

class Art(private val assets: AssetManager) {
    private fun load(path: String) = assets.open(path).use { BitmapFactory.decodeStream(it)!! }
    private fun tile(id: Int) = load("gfx/tile_${id.toString().padStart(4, '0')}.png")
    val cover = load("cover.png")
    val player = load("gfx/ship_0002.png")
    val planes = listOf(9, 5, 1).map { load("gfx/ship_000$it.png") }
    val drops = listOf(26, 24, 25).map { tile(it) }
    val flash = (4..8).map { tile(it) }
    val body = tile(29)
    val turret = tile(30)
    val bolt = tile(0)
    // Rasterize once so every projectile reuses the same pixel-art sprite.
    val bullet = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).also { bitmap ->
        val c = Canvas(bitmap)
        val p = Paint()
        fun disc(x: Float, y: Float, r: Float, color: Int) {
            p.color = color or -0x1000000
            c.drawCircle(x, y, r, p)
        }
        disc(8f, 8f, 7.5f, 0xb70c49)
        disc(8f, 7f, 6.5f, 0xff3440)
        disc(8f, 7f, 4.5f, 0xff9052)
        disc(7f, 6f, 3f, 0xfff2bb)
        disc(6f, 5f, 1.8f, 0xffffff)
    }
    private val water = makeWater()
    private val land = List(3) { makeIsland(it) }
    private val cloud = makeCloud()
    private val dest = RectF()
    private val sprite = Paint(0).apply { isFilterBitmap = false }
    private val shade = PorterDuffColorFilter(0xff03316c.toInt(), PorterDuff.Mode.SRC_IN)
    private val white = PorterDuffColorFilter(WHITE, PorterDuff.Mode.SRC_IN)

    fun stamp(c: Canvas, b: Bitmap, x: Float, y: Float, w: Float, h: Float = w,
              alpha: Int = 255, tint: Int = 0) {
        sprite.alpha = alpha.coerceIn(0,255)
        sprite.colorFilter = when (tint) { 1 -> white; 2 -> shade; else -> null }
        dest.set(x - w/2, y - h/2, x + w/2, y + h/2)
        c.drawBitmap(b, null, dest, sprite)
    }

    private fun makeWater(): Bitmap {
        val b = Bitmap.createBitmap(180, 512, Bitmap.Config.ARGB_8888)
        val r = Random(6)
        val colors = intArrayOf(0x0764b9,0x086dc0,0x0879c9,0x0686d0,0x0594d7,0x08a1da,0x0baee0)
        for (y in 0..511) for (x in 0..179) {
            val t = y * PI / 256
            val level = 3 + 1.35 * cos(x * .039 + 2 * t) + .9 * sin(4*t - x*.023) +
                .44 * cos(16*t + x*.12) + .18 * sin(64*t - x*.25)
            b.setPixel(x, y, colors[level.roundToInt().coerceIn(0,6)] or -0x1000000)
        }
        val c = Canvas(b)
        val p = Paint()
        repeat(840) {
            val x = r.nextInt(180).toFloat()
            val y = r.nextInt(512).toFloat()
            p.color = if (r.nextBoolean()) 0x295de9ff else 0x2000399d
            c.drawRect(x,y,x + r.nextInt(2,10),y+1,p)
            if (it % 3 == 0) c.drawRect(x-2,y+1,x+2,y+2,p)
        }
        return b
    }

    private fun makeIsland(seed: Int): Bitmap {
        val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val r = Random(seed + 42)
        for (j in 0..127) for (i in 0..127) {
            val x = (i-64) * if (seed == 2) 1.21 else 1.0
            val y = (j-64) * if (seed == 1) .98 else 1.15
            val angle = atan2(y, x)
            val d = hypot(x,y) + 3.9 * sin(3*angle+seed) + 2.8 * cos(5*angle-seed) +
                1.6 * sin(angle*9) + 1.1 * cos(17*angle+seed) + r.nextFloat() * .85
            val color = when {
                d > 55 -> 0
                d > 51 -> 0x3900edec
                d > 48 -> 0x8408d4dd.toInt()
                d > 44 -> 0xff37ddde.toInt()
                d > 42 -> 0xff93f4eb.toInt()
                d > 40.5 -> 0xfffffff4.toInt()
                d > 39 -> 0xffeeb259.toInt()
                d > 34 -> if (r.nextInt(19)==0) 0xfffff5be.toInt() else 0xffffdf81.toInt()
                d > 32 -> 0xff76aa42.toInt()
                d > 30 -> 0xffcee758.toInt()
                else -> 0xffb6d53c.toInt()
            }
            b.setPixel(i,j,color)
        }
        val c = Canvas(b)
        val p = Paint()
        fun box(x: Int,y: Int,w: Int,h: Int,color: Int) {
            p.color = color or -0x1000000
            c.drawRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),p)
        }
        repeat(75) {
            val x = r.nextInt(40,88)
            val y = r.nextInt(42,86)
            if (hypot(x-64f,y-64f)<24) box(x,y,2,1,if (it%2==0) 0x9bc83b else 0xcdea53)
        }
        // The open central landing pad stays visible when a tank is destroyed.
        box(48,50,32,30,0x74992d)
        box(49,49,30,29,0xe5ad5d)
        box(50,50,28,27,0xf4c36a)
        for (x in listOf(51,74)) for (y in listOf(51,73)) box(x,y,3,3,0xffec96)
        c.drawBitmap(tile(60),37f,50f,null)
        c.drawBitmap(tile(48),55f,36f,null)
        c.drawBitmap(tile(if (seed==1) 84 else 72),70f,43f,null)
        c.drawBitmap(tile(if (seed==0) 96 else 60),43f,66f,null)
        c.drawBitmap(tile(48),67f,72f,null)
        if (seed != 1) {
            for (j in 0..7) {
                box(57,85+j*3,10,3,0x85443a)
                box(57,85+j*3,10,2,0xd7834e)
                box(58,85+j*3,7,1,0xffbe67)
                if (j%3==1) for (x in listOf(55,66)) {
                    box(x,84+j*3,3,5,0x743a33)
                    box(x,84+j*3,3,2,0xffd076)
                }
            }
        }
        return b
    }

    private fun makeCloud(): Bitmap {
        val b = Bitmap.createBitmap(104,55,Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint()
        val bumps = arrayOf(intArrayOf(17,32,11),intArrayOf(32,29,17),intArrayOf(53,24,21),
            intArrayOf(70,31,15),intArrayOf(84,35,10),intArrayOf(50,39,11))
        for (n in 0..2) {
            p.color = intArrayOf(0xff75cbf3.toInt(),0xffc3f4ff.toInt(), WHITE)[n]
            for (a in bumps) c.drawCircle(a[0].toFloat(),a[1]-n*2f,a[2]-n*1.3f,p)
        }
        return b
    }

    private val sparkle = Paint()
    fun sea(c: Canvas, game: Battle) {
        var y = game.scroll % 1024 - 1024
        while (y < game.height) {
            stamp(c, water,180f,y+512,360f,1024f)
            y += 1024
        }
        repeat(68) {
            val sx = ((it*113 + 23) % 360).toFloat()
            val sy = (it*79 + game.scroll*1.14f) % (game.height+40) - 20
            val f = sin(game.time*3.1f + it*1.78f)
            if (f > 0) {
                sparkle.color = ICE
                sparkle.alpha = (f*155).toInt()
                c.drawRect(sx-5*f,sy,sx+5*f,sy+1.6f,sparkle)
                if (it%3==0) c.drawRect(sx-1,sy-3*f,sx+1,sy+3*f,sparkle)
            }
        }
        for (i in game.islands.indices) {
            val island = game.islands[i]
            stamp(c,land[island.variant],island.x,island.y,256f)
        }
        repeat(5) {
            val cy = (game.scroll * 1.65f + it*245 + 410) % 1225 - 64
            val cx = (if (it%2==0) 345f else 16f) + 33*sin(it+game.time*.19f)
            stamp(c,cloud,cx+8,cy+23,189f,100f,47,2)
            stamp(c,cloud,cx,cy,189f,100f,156)
        }
    }
}
