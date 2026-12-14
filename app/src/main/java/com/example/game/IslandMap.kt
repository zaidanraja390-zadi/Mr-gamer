package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.data.model.GameMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

data class PoiZone(
    val name: String,
    val center: Offset,
    val radius: Float,
)

data class WallRect(
    val rect: Rect,
    val isInteriorFloor: Boolean = false,
    val isCrate: Boolean = false,
)

data class TreeObstacle(
    val center: Offset,
    val radius: Float,
    val isRock: Boolean = false,
)

data class ExplosiveBarrel(
    val id: Int,
    val pos: Offset,
    val hp: Float = 60f,
    val exploded: Boolean = false,
)

data class IslandMap(
    val worldSize: Float,
    val islandCenter: Offset,
    val islandRadius: Float,
    val pois: List<PoiZone>,
    val buildings: List<Rect>,
    val walls: List<Rect>,
    val trees: List<TreeObstacle>,
    val riverStart: Offset,
    val riverEnd: Offset,
    val riverWidth: Float,
    val bridges: List<Rect>,
    val lootSpawnPoints: List<Offset>,
) {
    fun isPointInsideSolid(p: Offset, radius: Float): Boolean {
        for (w in walls) {
            val closestX = p.x.coerceIn(w.left, w.right)
            val closestY = p.y.coerceIn(w.top, w.bottom)
            val dx = p.x - closestX
            val dy = p.y - closestY
            if (dx * dx + dy * dy < radius * radius) return true
        }
        for (t in trees) {
            val trunkR = if (t.isRock) t.radius else t.radius * 0.42f
            val dx = p.x - t.center.x
            val dy = p.y - t.center.y
            val r = radius + trunkR
            if (dx * dx + dy * dy < r * r) return true
        }
        return false
    }

    fun resolveMovement(from: Offset, desired: Offset, radius: Float): Offset {
        val margin = 48f
        var x = desired.x.coerceIn(margin, worldSize - margin)
        var y = desired.y.coerceIn(margin, worldSize - margin)

        // Try X then Y sliding against walls and trunks/rocks
        var resolved = Offset(x, y)
        for (pass in 0..1) {
            for (w in walls) {
                val closestX = resolved.x.coerceIn(w.left, w.right)
                val closestY = resolved.y.coerceIn(w.top, w.bottom)
                val dx = resolved.x - closestX
                val dy = resolved.y - closestY
                val distSq = dx * dx + dy * dy
                if (distSq < radius * radius) {
                    val dist = sqrt(distSq)
                    if (dist > 0.001f) {
                        val push = radius - dist
                        resolved = Offset(
                            resolved.x + (dx / dist) * push,
                            resolved.y + (dy / dist) * push,
                        )
                    } else {
                        // Inside rect center fallback
                        val leftPen = abs(resolved.x - w.left)
                        val rightPen = abs(w.right - resolved.x)
                        val topPen = abs(resolved.y - w.top)
                        val botPen = abs(w.bottom - resolved.y)
                        val minPen = min(min(leftPen, rightPen), min(topPen, botPen))
                        resolved = when (minPen) {
                            leftPen -> Offset(w.left - radius, resolved.y)
                            rightPen -> Offset(w.right + radius, resolved.y)
                            topPen -> Offset(resolved.x, w.top - radius)
                            else -> Offset(resolved.x, w.bottom + radius)
                        }
                    }
                }
            }
            for (t in trees) {
                val trunkR = if (t.isRock) t.radius else t.radius * 0.42f
                val dx = resolved.x - t.center.x
                val dy = resolved.y - t.center.y
                val minDist = radius + trunkR
                val distSq = dx * dx + dy * dy
                if (distSq < minDist * minDist && distSq > 0.0001f) {
                    val dist = sqrt(distSq)
                    val push = minDist - dist
                    resolved = Offset(
                        resolved.x + (dx / dist) * push,
                        resolved.y + (dy / dist) * push,
                    )
                }
            }
        }
        return Offset(
            resolved.x.coerceIn(margin, worldSize - margin),
            resolved.y.coerceIn(margin, worldSize - margin),
        )
    }

    fun hasLineOfSight(a: Offset, b: Offset, glooWalls: List<GlooWallBarrier>): Boolean {
        for (w in walls) {
            if (segmentIntersectsRect(a, b, w)) return false
        }
        for (g in glooWalls) {
            if (g.hp > 0f && segmentIntersectsSegment(a, b, g.start, g.end)) return false
        }
        return true
    }

    fun segmentHitsWall(a: Offset, b: Offset): Offset? {
        var best: Offset? = null
        var bestT = Float.MAX_VALUE
        for (w in walls) {
            val hit = segmentRectIntersection(a, b, w) ?: continue
            val dx = hit.x - a.x
            val dy = hit.y - a.y
            val d = dx * dx + dy * dy
            if (d < bestT) {
                bestT = d
                best = hit
            }
        }
        for (t in trees) {
            if (!t.isRock) continue
            if (segmentIntersectsCircle(a, b, t.center, t.radius)) {
                val d = (t.center.x - a.x) * (t.center.x - a.x) + (t.center.y - a.y) * (t.center.y - a.y)
                if (d < bestT) {
                    bestT = d
                    best = t.center
                }
            }
        }
        return best
    }

    fun isInWater(p: Offset): Boolean {
        val distFromCenter = (p - islandCenter).getDistance()
        if (distFromCenter > islandRadius) return true
        for (bridge in bridges) {
            if (bridge.contains(p)) return false
        }
        val distToRiver = pointToSegmentDistance(p, riverStart, riverEnd)
        return distToRiver < riverWidth * 0.5f
    }

    companion object {
        fun generate(mode: GameMode, seed: Int): IslandMap {
            val rng = Random(seed)
            return when (mode) {
                GameMode.BR -> generateBermuda(rng)
                GameMode.CS -> generateClashSquadArena(rng)
                GameMode.LW -> generateLoneWolfArena(rng)
            }
        }

        private fun generateBermuda(rng: Random): IslandMap {
            val size = 2800f
            val center = Offset(size / 2f, size / 2f)
            val pois = listOf(
                PoiZone("PEAK", Offset(1400f, 920f), 260f),
                PoiZone("CLOCK TOWER", Offset(1150f, 1420f), 240f),
                PoiZone("BIMASAKTI", Offset(1720f, 1480f), 250f),
                PoiZone("FACTORY", Offset(1750f, 2060f), 240f),
                PoiZone("POCHINOK", Offset(920f, 1980f), 220f),
                PoiZone("MILL", Offset(2050f, 780f), 210f),
                PoiZone("SHIPYARD", Offset(780f, 760f), 210f),
            )

            val buildings = mutableListOf<Rect>()
            val walls = mutableListOf<Rect>()
            val lootPoints = mutableListOf<Offset>()

            for (poi in pois) {
                val buildingCount = 3 + rng.nextInt(2)
                for (i in 0 until buildingCount) {
                    val angle = (i.toFloat() / buildingCount) * (2f * Math.PI.toFloat()) + rng.nextFloat() * 0.5f
                    val dist = 70f + rng.nextFloat() * 115f
                    val bw = 110f + rng.nextFloat() * 65f
                    val bh = 95f + rng.nextFloat() * 55f
                    val cx = (poi.center.x + kotlin.math.cos(angle) * dist).coerceIn(360f, size - 360f)
                    val cy = (poi.center.y + kotlin.math.sin(angle) * dist).coerceIn(360f, size - 360f)
                    val bRect = Rect(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f)
                    if (buildings.none { it.inflate(24f).overlaps(bRect) }) {
                        buildings.add(bRect)
                        addBuildingWallsWithDoors(bRect, walls)
                        lootPoints.add(Offset(bRect.center.x - 18f, bRect.center.y))
                        lootPoints.add(Offset(bRect.center.x + 18f, bRect.center.y + 12f))
                    }
                }
                // Outdoor crates near POI center
                lootPoints.add(poi.center + Offset(rng.nextFloat() * 40f - 20f, rng.nextFloat() * 40f - 20f))
            }

            // Scattered roadside huts & cover walls
            for (i in 0 until 14) {
                val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
                val dist = 220f + rng.nextFloat() * 920f
                val cx = center.x + kotlin.math.cos(angle) * dist
                val cy = center.y + kotlin.math.sin(angle) * dist
                val bRect = Rect(cx - 48f, cy - 42f, cx + 48f, cy + 42f)
                if (buildings.none { it.inflate(30f).overlaps(bRect) }) {
                    buildings.add(bRect)
                    addBuildingWallsWithDoors(bRect, walls)
                    lootPoints.add(bRect.center)
                }
            }

            val riverStart = Offset(220f, 1680f)
            val riverEnd = Offset(2580f, 1210f)
            val riverWidth = 86f
            val bridges = listOf(
                Rect(980f, 1450f, 1090f, 1620f),
                Rect(1840f, 1280f, 1950f, 1450f),
            )

            val trees = mutableListOf<TreeObstacle>()
            for (i in 0 until 135) {
                val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
                val dist = 120f + rng.nextFloat() * 1120f
                val pos = Offset(
                    center.x + kotlin.math.cos(angle) * dist,
                    center.y + kotlin.math.sin(angle) * dist,
                )
                val isRock = i % 4 == 0
                val radius = if (isRock) 22f + rng.nextFloat() * 14f else 28f + rng.nextFloat() * 14f
                val nearBuilding = buildings.any { it.inflate(42f).contains(pos) }
                val inRiver = pointToSegmentDistance(pos, riverStart, riverEnd) < riverWidth
                if (!nearBuilding && !inRiver) {
                    trees.add(TreeObstacle(pos, radius, isRock))
                }
            }

            return IslandMap(
                worldSize = size,
                islandCenter = center,
                islandRadius = 1260f,
                pois = pois,
                buildings = buildings,
                walls = walls,
                trees = trees,
                riverStart = riverStart,
                riverEnd = riverEnd,
                riverWidth = riverWidth,
                bridges = bridges,
                lootSpawnPoints = lootPoints,
            )
        }

        private fun generateClashSquadArena(rng: Random): IslandMap {
            val size = 1400f
            val center = Offset(700f, 700f)
            val buildings = mutableListOf<Rect>()
            val walls = mutableListOf<Rect>()
            val layout = listOf(
                Rect(590f, 590f, 810f, 810f), // Central Clock Tower pavilion
                Rect(300f, 380f, 440f, 520f),
                Rect(960f, 380f, 1100f, 520f),
                Rect(300f, 880f, 440f, 1020f),
                Rect(960f, 880f, 1100f, 1020f),
            )
            for (b in layout) {
                buildings.add(b)
                addBuildingWallsWithDoors(b, walls)
            }
            // Tactical cover containers
            walls.add(Rect(490f, 670f, 530f, 750f))
            walls.add(Rect(870f, 650f, 910f, 730f))
            walls.add(Rect(660f, 430f, 740f, 465f))
            walls.add(Rect(660f, 935f, 740f, 970f))

            val trees = listOf(
                TreeObstacle(Offset(230f, 700f), 28f, isRock = true),
                TreeObstacle(Offset(1170f, 700f), 28f, isRock = true),
                TreeObstacle(Offset(530f, 260f), 32f, isRock = false),
                TreeObstacle(Offset(870f, 1140f), 32f, isRock = false),
            )

            return IslandMap(
                worldSize = size,
                islandCenter = center,
                islandRadius = 920f,
                pois = listOf(PoiZone("CLOCK TOWER", center, 220f)),
                buildings = buildings,
                walls = walls,
                trees = trees,
                riverStart = Offset(-500f, -500f),
                riverEnd = Offset(-400f, -400f),
                riverWidth = 10f,
                bridges = emptyList(),
                lootSpawnPoints = listOf(center),
            )
        }

        private fun generateLoneWolfArena(rng: Random): IslandMap {
            val size = 1050f
            val center = Offset(525f, 525f)
            val walls = listOf(
                Rect(330f, 330f, 390f, 430f),
                Rect(660f, 620f, 720f, 720f),
                Rect(650f, 330f, 720f, 390f),
                Rect(330f, 660f, 400f, 720f),
                Rect(490f, 490f, 560f, 560f),
            )
            return IslandMap(
                worldSize = size,
                islandCenter = center,
                islandRadius = 750f,
                pois = listOf(PoiZone("IRON CAGE", center, 180f)),
                buildings = emptyList(),
                walls = walls,
                trees = emptyList(),
                riverStart = Offset(-500f, -500f),
                riverEnd = Offset(-400f, -400f),
                riverWidth = 10f,
                bridges = emptyList(),
                lootSpawnPoints = listOf(center),
            )
        }

        private fun addBuildingWallsWithDoors(b: Rect, walls: MutableList<Rect>) {
            val t = 12f
            val doorGap = 36f
            val midX = (b.left + b.right) / 2f
            val midY = (b.top + b.bottom) / 2f
            // Top wall with door gap
            walls.add(Rect(b.left, b.top, midX - doorGap / 2f, b.top + t))
            walls.add(Rect(midX + doorGap / 2f, b.top, b.right, b.top + t))
            // Bottom wall with door gap
            walls.add(Rect(b.left, b.bottom - t, midX - doorGap / 2f, b.bottom))
            walls.add(Rect(midX + doorGap / 2f, b.bottom - t, b.right, b.bottom))
            // Left wall with side gap
            walls.add(Rect(b.left, b.top, b.left + t, midY - doorGap / 2f))
            walls.add(Rect(b.left, midY + doorGap / 2f, b.left + t, b.bottom))
            // Right solid wall
            walls.add(Rect(b.right - t, b.top, b.right, b.bottom))
        }
    }
}

fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val lenSq = ab.x * ab.x + ab.y * ab.y
    if (lenSq < 0.0001f) return (p - a).getDistance()
    val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / lenSq).coerceIn(0f, 1f)
    val proj = Offset(a.x + t * ab.x, a.y + t * ab.y)
    return (p - proj).getDistance()
}

fun segmentIntersectsCircle(a: Offset, b: Offset, c: Offset, r: Float): Boolean {
    return pointToSegmentDistance(c, a, b) <= r
}

fun segmentIntersectsRect(a: Offset, b: Offset, rect: Rect): Boolean {
    return segmentRectIntersection(a, b, rect) != null
}

fun segmentRectIntersection(a: Offset, b: Offset, rect: Rect): Offset? {
    var t0 = 0f
    var t1 = 1f
    val dx = b.x - a.x
    val dy = b.y - a.y
    val p = floatArrayOf(-dx, dx, -dy, dy)
    val q = floatArrayOf(a.x - rect.left, rect.right - a.x, a.y - rect.top, rect.bottom - a.y)
    for (i in 0 until 4) {
        if (abs(p[i]) < 1e-6f) {
            if (q[i] < 0f) return null
        } else {
            val t = q[i] / p[i]
            if (p[i] < 0f) {
                if (t > t1) return null
                if (t > t0) t0 = t
            } else {
                if (t < t0) return null
                if (t < t1) t1 = t
            }
        }
    }
    return Offset(a.x + t0 * dx, a.y + t0 * dy)
}

fun segmentIntersectsSegment(p1: Offset, p2: Offset, p3: Offset, p4: Offset): Boolean {
    val d1 = direction(p3, p4, p1)
    val d2 = direction(p3, p4, p2)
    val d3 = direction(p1, p2, p3)
    val d4 = direction(p1, p2, p4)
    if (((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
        ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
    ) return true
    return false
}

private fun direction(pi: Offset, pj: Offset, pk: Offset): Float =
    (pk.x - pi.x) * (pj.y - pi.y) - (pj.x - pi.x) * (pk.y - pi.y)
