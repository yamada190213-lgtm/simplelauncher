package com.example.simplelauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random

private val BODY = Color(0xFF14141C)
private val RIM = Color(0xCCBFC2FF)   // 暗い背景でも見えるように縁を薄く光らせる
private val EYE = Color(0xFFFFD23F)
private val NOSE = Color(0xFFFF8FA3)
private val ZZZ = Color(0xFFD6E6FF)

class Px(val x: Int, val y: Int, val color: Color)

/** k=体 e=目 p=鼻 l=閉じた目  /  輪郭(RIM)は自動生成 */
class Sprite(rows: List<String>) {
    val w: Int
    val h: Int
    val cells: List<Px>

    init {
        val inner = rows.maxOf { it.length }
        w = inner + 2
        h = rows.size + 2
        val grid = Array(h) { arrayOfNulls<Color>(w) }
        rows.forEachIndexed { r, line ->
            line.padEnd(inner, '.').forEachIndexed { c, ch ->
                val col = when (ch) {
                    'k' -> BODY
                    'e' -> EYE
                    'p' -> NOSE
                    'l' -> RIM
                    else -> null
                }
                if (col != null) grid[r + 1][c + 1] = col
            }
        }
        val out = mutableListOf<Px>()
        for (y in 0 until h) for (x in 0 until w) {
            val c = grid[y][x]
            if (c != null) {
                out += Px(x, y, c)
            } else {
                val near = (y > 0 && grid[y - 1][x] != null) ||
                    (y < h - 1 && grid[y + 1][x] != null) ||
                    (x > 0 && grid[y][x - 1] != null) ||
                    (x < w - 1 && grid[y][x + 1] != null)
                if (near) out += Px(x, y, RIM)
            }
        }
        cells = out
    }
}

object CatSprites {
    val walkA = Sprite(listOf(
        ".........k...k",
        "k........kkkkk",
        "k........kkkek",
        "k..kkkkkkkkkkp",
        "kkkkkkkkkkkkk.",
        ".kkkkkkkkkkkk.",
        "..kkkkkkkkkk..",
        "..kk......kk..",
        "..kk......kk.."
    ))
    val walkB = Sprite(listOf(
        ".........k...k",
        "k........kkkkk",
        "k........kkkek",
        "k..kkkkkkkkkkp",
        "kkkkkkkkkkkkk.",
        ".kkkkkkkkkkkk.",
        "..kkkkkkkkkk..",
        "....kk..kk....",
        "...kk....kk..."
    ))
    val jump = Sprite(listOf(
        ".........k...k",
        "k........kkkkk",
        "k........kkkek",
        "k..kkkkkkkkkkp",
        "kkkkkkkkkkkkk.",
        ".kkkkkkkkkkkk.",
        "..kkkkkkkkkk..",
        "kk........kkk."
    ))
    val sitA = Sprite(listOf(
        ".....k...k",
        ".....kkkkk",
        ".....kkkek",
        ".....kkkkp",
        "....kkkkk.",
        "...kkkkkkk",
        "..kkkkkkk.",
        "..kkkkkkk.",
        ".kkkkkkkkk",
        "kkkkkkkkkk"
    ))
    val sitB = Sprite(listOf(
        ".....k...k",
        ".....kkkkk",
        ".....kkkek",
        ".....kkkkp",
        "....kkkkk.",
        "...kkkkkkk",
        "..kkkkkkk.",
        "..kkkkkkk.",
        "k.kkkkkkkk",
        ".kkkkkkkkk"
    ))
    val sleep = Sprite(listOf(
        "........k..k",
        "........kkkk",
        "..kkkkkkkllk",
        ".kkkkkkkkkkk",
        "kkkkkkkkkkkk"
    ))
}

enum class CatAnim { SIT, WALK, SLEEP, JUMP, CLIMB }

class CatState {
    var x by mutableFloatStateOf(0f)       // 中心x
    var feetY by mutableFloatStateOf(0f)   // 足元y (登り中は尻尾側)
    var flip by mutableStateOf(false)      // true = 左向き
    var anim by mutableStateOf(CatAnim.SIT)
    var frame by mutableIntStateOf(0)
    var clock by mutableFloatStateOf(0f)
}

private const val PX_DP = 4f // ドット1つの大きさ(dp)

@Composable
fun PixelCatLayer(surfaces: Map<String, Rect>, floorInsetPx: Float) {
    val cat = remember { CatState() }
    val density = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }

    Box(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        Canvas(Modifier.fillMaxSize()) { drawCat(cat, density) }
    }

    LaunchedEffect(size, floorInsetPx) {
        if (size.width > 0 && size.height > 0) {
            runCat(cat, surfaces, size, size.height - floorInsetPx - 2f * density, density)
        }
    }
}

// ---------------------------------------------------------------- 描画

private fun DrawScope.drawCat(cat: CatState, density: Float) {
    val px = PX_DP * density
    val sprite = when (cat.anim) {
        CatAnim.WALK, CatAnim.CLIMB -> if (cat.frame == 0) CatSprites.walkA else CatSprites.walkB
        CatAnim.SIT -> if (cat.frame == 0) CatSprites.sitA else CatSprites.sitB
        CatAnim.SLEEP -> CatSprites.sleep
        CatAnim.JUMP -> CatSprites.jump
    }
    val sx = (cat.x / px).roundToInt() * px

    if (cat.anim == CatAnim.CLIMB) {
        // 90度回転させて壁(画面)をよじ登る
        val cy = cat.feetY - sprite.w * px / 2f
        drawSpriteCentered(sprite, sx, cy, px, cat.flip, if (cat.flip) 90f else -90f)
    } else {
        val sy = (cat.feetY / px).roundToInt() * px
        val cy = sy - (sprite.h - 1) * px + sprite.h * px / 2f
        drawSpriteCentered(sprite, sx, cy, px, cat.flip, 0f)
        if (cat.anim == CatAnim.SLEEP) {
            val t = (cat.clock % 2.4f) / 2.4f
            val zx = sx + (if (cat.flip) -5f else 4f) * px
            val zy = cy - sprite.h * px / 2f - 3f * px - t * 5f * px
            val color = ZZZ.copy(alpha = 1f - t)
            val z = listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1, 0 to 2, 1 to 2, 2 to 2)
            for ((dx, dy) in z) {
                drawRect(color, Offset(zx + dx * px * 0.8f, zy + dy * px * 0.8f), Size(px * 0.8f, px * 0.8f))
            }
        }
    }
}

private fun DrawScope.drawSpriteCentered(
    s: Sprite, cx: Float, cy: Float, px: Float, flip: Boolean, rotation: Float
) {
    val left = cx - s.w * px / 2f
    val top = cy - s.h * px / 2f
    val pivot = Offset(cx, cy)
    withTransform({
        if (rotation != 0f) rotate(rotation, pivot)
        if (flip) scale(-1f, 1f, pivot)
    }) {
        for (c in s.cells) {
            drawRect(c.color, Offset(left + c.x * px, top + c.y * px), Size(px, px))
        }
    }
}

// ---------------------------------------------------------------- 行動AI

private enum class Phase { IDLE, WALK, JUMP, CLIMB }

private suspend fun runCat(
    cat: CatState,
    surfaces: Map<String, Rect>,
    size: IntSize,
    floorY: Float,
    dp: Float
) {
    val rnd = Random(System.nanoTime())
    val floor = Rect(0f, floorY, size.width.toFloat(), floorY + 2f)
    val reach = 190f * dp

    // 足場の取得。画面外に出たアイコンなどは null
    fun surf(key: String): Rect? {
        if (key == "floor") return floor
        val r = surfaces[key] ?: return null
        return if (r.width >= 40f * dp && r.height >= 30f * dp && r.top > 0f && r.bottom < floorY) r else null
    }

    var curKey = "floor"
    var phase = Phase.IDLE
    var timer = 1f
    var idleAnim = CatAnim.SIT
    var walkTargetX = 0f
    var pendingClimb = false
    var queuedGoal: String? = null
    var jumpKey = "floor"
    var jx0 = 0f; var jy0 = 0f; var jT = 0f; var jDur = 0.6f; var jH = 0f; var landFrac = 0.5f
    var climbKey = "floor"
    var climbFrac = 0.12f

    cat.x = size.width * 0.5f
    cat.feetY = floorY
    cat.anim = CatAnim.SIT

    fun startIdle(minT: Float, maxT: Float) {
        phase = Phase.IDLE
        idleAnim = if (rnd.nextFloat() < 0.35f) CatAnim.SLEEP else CatAnim.SIT
        timer = minT + rnd.nextFloat() * (maxT - minT)
    }

    fun startJump(key: String, frac: Float) {
        val tr = surf(key) ?: return
        jumpKey = key
        landFrac = frac
        jx0 = cat.x; jy0 = cat.feetY; jT = 0f
        val tx = tr.left + tr.width * frac
        val dist = hypot(tx - jx0, tr.top - jy0)
        jDur = 0.4f + dist / (1100f * dp)
        jH = 24f * dp + dist * 0.12f
        cat.flip = tx < jx0
        phase = Phase.JUMP
    }

    fun dropToFloor() {
        startJump("floor", (cat.x / size.width).coerceIn(0.05f, 0.95f))
    }

    fun planTo(key: String, cur: Rect) {
        val tr = surf(key)
        if (tr == null) { startIdle(1f, 2f); return }
        val climbNeeded = tr.top < cur.top - reach
        if (!climbNeeded) {
            startJump(key, 0.2f + 0.6f * rnd.nextFloat())
            return
        }
        if (curKey != "floor") {
            // 高い所へは一度床に降りてからよじ登る
            queuedGoal = key
            startJump("floor", 0.1f + 0.8f * rnd.nextFloat())
            return
        }
        climbKey = key
        climbFrac = if (rnd.nextBoolean()) 0.12f else 0.88f
        walkTargetX = tr.left + tr.width * climbFrac
        pendingClimb = true
        phase = Phase.WALK
    }

    fun decide() {
        val cur = surf(curKey) ?: floor
        val q = queuedGoal
        queuedGoal = null
        if (q != null && surf(q) != null) { planTo(q, cur); return }

        val cands = (surfaces.keys + "floor").filter { k ->
            if (k == curKey) return@filter false
            val r = surf(k) ?: return@filter false
            r.top >= cur.top - reach || r.width > 200f * dp
        }
        if (cands.isEmpty() || rnd.nextFloat() < 0.25f) {
            if (cur.width > 80f * dp) {
                walkTargetX = cur.left + 14f * dp + rnd.nextFloat() * (cur.width - 28f * dp)
                pendingClimb = false
                phase = Phase.WALK
            } else {
                startIdle(2f, 5f)
            }
        } else {
            planTo(cands.random(rnd), cur)
        }
    }

    var last = 0L
    var animT = 0f
    while (true) {
        val now = withFrameNanos { it }
        val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
        last = now
        animT += dt
        cat.clock = animT

        when (phase) {
            Phase.IDLE -> {
                val r = surf(curKey)
                if (r == null) {
                    dropToFloor()
                } else {
                    cat.feetY = r.top
                    val m = 12f * dp
                    cat.x = if (r.width > 2 * m) cat.x.coerceIn(r.left + m, r.right - m) else r.center.x
                    cat.anim = idleAnim
                    cat.frame = ((animT / 0.5f).toInt()) % 2
                    timer -= dt
                    if (timer <= 0f) decide()
                }
            }

            Phase.WALK -> {
                val r = surf(curKey)
                if (r == null) {
                    pendingClimb = false
                    dropToFloor()
                } else {
                    if (pendingClimb) {
                        val ct = surf(climbKey)
                        if (ct == null) { pendingClimb = false; startIdle(1f, 2f) }
                        else walkTargetX = ct.left + ct.width * climbFrac
                    }
                    if (phase == Phase.WALK) {
                        cat.feetY = r.top
                        val diff = walkTargetX - cat.x
                        cat.flip = diff < 0f
                        cat.anim = CatAnim.WALK
                        cat.frame = ((animT / 0.14f).toInt()) % 2
                        val step = 62f * dp * dt
                        if (abs(diff) <= step) {
                            cat.x = walkTargetX
                            if (pendingClimb) {
                                pendingClimb = false
                                cat.flip = climbFrac > 0.5f
                                phase = Phase.CLIMB
                            } else {
                                startIdle(2f, 6f)
                            }
                        } else {
                            cat.x += sign(diff) * step
                        }
                    }
                }
            }

            Phase.CLIMB -> {
                val tr = surf(climbKey)
                if (tr == null) {
                    dropToFloor()
                } else {
                    cat.x = tr.left + tr.width * climbFrac
                    cat.anim = CatAnim.CLIMB
                    cat.frame = ((animT / 0.16f).toInt()) % 2
                    cat.feetY -= 58f * dp * dt
                    val centerY = cat.feetY - CatSprites.walkA.w * PX_DP * dp / 2f
                    if (centerY <= tr.top) startJump(climbKey, climbFrac)
                }
            }

            Phase.JUMP -> {
                jT += dt
                val t0 = surf(jumpKey)
                val tr = if (t0 != null) t0 else {
                    jumpKey = "floor"
                    landFrac = (cat.x / size.width).coerceIn(0.05f, 0.95f)
                    floor
                }
                val s = (jT / jDur).coerceIn(0f, 1f)
                val tx = tr.left + tr.width * landFrac
                cat.x = jx0 + (tx - jx0) * s
                cat.feetY = jy0 + (tr.top - jy0) * s - 4f * jH * s * (1f - s)
                cat.anim = CatAnim.JUMP
                if (s >= 1f) {
                    curKey = jumpKey
                    if (queuedGoal != null) {
                        phase = Phase.IDLE
                        idleAnim = CatAnim.SIT
                        timer = 0.25f
                    } else {
                        startIdle(2f, 6f)
                    }
                }
            }
        }
    }
}
