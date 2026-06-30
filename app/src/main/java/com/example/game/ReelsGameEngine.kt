package com.example.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.sin
import kotlin.math.cos
import kotlin.random.Random

// Platform data structure representing the sliding metallic disks
data class Platform(
    val id: Int,
    var xBase: Float,      // Base X position (center of the rod)
    var yCenter: Float,    // Center Y of vertical oscillation
    var yRange: Float,     // Amplitude of vertical oscillation
    var xRange: Float,     // Amplitude of horizontal shifting/spring drift
    var speedY: Float,     // Frequency of vertical movement
    var speedX: Float,     // Frequency of horizontal drift
    var timeY: Float = Random.nextFloat() * 10f,
    var timeX: Float = Random.nextFloat() * 10f,
    var width: Float = 140f,
    var height: Float = 30f,
    var currentX: Float = 0f,
    var currentY: Float = 0f,
    var isHit: Boolean = false // Tracked to ensure sequential platforming
) {
    fun update(dt: Float) {
        timeY += speedY * dt
        timeX += speedX * dt
        // Sine/Cosine easing for smooth oscillatory movement (yoyo)
        currentY = yCenter + sin(timeY) * yRange
        currentX = xBase + sin(timeX) * xRange
    }
}

val ballColors = listOf(
    Color(0xFFFF4081), // Neon Pink
    Color(0xFF00E676), // Neon Green
    Color(0xFF00B0FF), // Neon Blue
    Color(0xFFFFD600), // Neon Yellow
    Color(0xFFD500F9), // Neon Purple
    Color(0xFFFF6D00)  // Neon Orange
)

fun getRandomBallColor(): Color {
    return ballColors.random()
}

// Ball representation
data class Ball(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var isFired: Boolean = false,
    val radius: Float = 22f,
    var trail: List<Pair<Float, Float>> = emptyList(),
    val color: Color = Color(0xFFFF4081)
)

// Particle effect data representation
data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    var life: Float = 1.0f, // 1.0 down to 0.0
    val size: Float,
    val type: String = "spark" // "spark", "heart", "star"
)

enum class GameState {
    PLAYING,
    LEVEL_WON
}

enum class ScreenState {
    LOADER,
    MENU,
    PLAYING
}

class ReelsGameEngine {
    // Game variables using Compose state for seamless reactivity
    var currentScreen by mutableStateOf(ScreenState.LOADER)
    var level by mutableStateOf(1)
    var score by mutableStateOf(40) // Default starting score 40
    var totalShots by mutableStateOf(0)
    var successesInLevel by mutableStateOf(0)
    var currentGameState by mutableStateOf(GameState.PLAYING)
    
    // Reels UI stats (interactive!)
    var likes by mutableStateOf(14200)
    var comments by mutableStateOf(432)
    var shares by mutableStateOf(128)
    var saves by mutableStateOf(95)
    var isFollowing by mutableStateOf(false)
    var showCommentsSheet by mutableStateOf(false)
    var isMuted by mutableStateOf(false)

    // Layout boundaries set when rendering
    var screenWidth = 1080f
    var screenHeight = 1920f

    // Pinwheels & launcher visual states
    var pinwheelAngle by mutableStateOf(0f)
    var launcherRecoil by mutableStateOf(0f) // Recoil shrink effect on shoot
    var launcherAngle by mutableStateOf(-62f) // Adjustable launcher angle in degrees

    // Ball and Platforms lists
    var activeBalls by mutableStateOf(emptyList<Ball>())
    var platforms by mutableStateOf(emptyList<Platform>())
    var particles = mutableListOf<Particle>()

    // Color indices for successive balls
    var nextColorIndex = 0

    // Bucket position (top right corner area)
    var bucketX by mutableStateOf(0f)
    var bucketY by mutableStateOf(0f)
    val bucketWidth = 160f
    val bucketHeight = 140f

    init {
        resetLevel()
    }

    // Configures level parameters, increasing difficulty with level scale
    fun resetLevel() {
        successesInLevel = 0
        currentGameState = GameState.PLAYING
        score = 40 // Starting score is 40
        
        // Base width for disks shrinks as level progresses (harder to aim!) - wider columns as requested!
        val diskWidth = (175f - (level - 1) * 8f).coerceAtLeast(120f)
        
        // Setup levels with unique, beautifully-designed stair/progressive challenges
        platforms = when (level) {
            1 -> {
                // Stage 1: "The Gentle Twin Step" (دو پله ملایم)
                // Just 2 extremely wide platforms arranged in a gentle rising stair layout. Slow vertical drift.
                listOf(
                    Platform(
                        id = 1,
                        xBase = screenWidth * 0.36f,
                        yCenter = screenHeight * 0.65f,
                        yRange = 25f,
                        xRange = 0f,
                        speedY = 0.9f,
                        speedX = 0f,
                        width = diskWidth + 35f
                    ),
                    Platform(
                        id = 2,
                        xBase = screenWidth * 0.64f,
                        yCenter = screenHeight * 0.52f,
                        yRange = 30f,
                        xRange = 0f,
                        speedY = 1.1f,
                        speedX = 0f,
                        width = diskWidth + 20f
                    )
                )
            }
            2 -> {
                // Stage 2: "The Zig-Zag Cascade" (آبشار زیگزاگی)
                // 3 wide platforms arranged in a staggered left-right alternating configuration.
                listOf(
                    Platform(
                        id = 1,
                        xBase = screenWidth * 0.32f,
                        yCenter = screenHeight * 0.65f,
                        yRange = 40f,
                        xRange = 0f,
                        speedY = 1.2f,
                        speedX = 0f,
                        width = diskWidth + 10f
                    ),
                    Platform(
                        id = 2,
                        xBase = screenWidth * 0.58f,
                        yCenter = screenHeight * 0.53f,
                        yRange = 45f,
                        xRange = 0f,
                        speedY = 1.4f,
                        speedX = 0f,
                        width = diskWidth + 10f
                    ),
                    Platform(
                        id = 3,
                        xBase = screenWidth * 0.44f,
                        yCenter = screenHeight * 0.41f,
                        yRange = 40f,
                        xRange = 0f,
                        speedY = 1.5f,
                        speedX = 0f,
                        width = diskWidth + 10f
                    )
                )
            }
            3 -> {
                // Stage 3: "The Wave Sinker" (رقص افقی)
                // 3 platforms moving horizontally in opposite directions, creating a beautiful swaying gate.
                listOf(
                    Platform(
                        id = 1,
                        xBase = screenWidth * 0.33f,
                        yCenter = screenHeight * 0.65f,
                        yRange = 0f,
                        xRange = 45f,
                        speedY = 0f,
                        speedX = 1.4f,
                        width = diskWidth
                    ),
                    Platform(
                        id = 2,
                        xBase = screenWidth * 0.54f,
                        yCenter = screenHeight * 0.54f,
                        yRange = 0f,
                        xRange = 55f,
                        speedY = 0f,
                        speedX = -1.6f, // opposite direction
                        width = diskWidth
                    ),
                    Platform(
                        id = 3,
                        xBase = screenWidth * 0.74f,
                        yCenter = screenHeight * 0.44f,
                        yRange = 0f,
                        xRange = 45f,
                        speedY = 0f,
                        speedX = 1.8f,
                        width = diskWidth
                    )
                )
            }
            4 -> {
                // Stage 4: "The High-Low Elevator" (آسانسور آسمانی)
                // 3 platforms moving vertically with huge ranges and offset phase angles (elevator pattern).
                listOf(
                    Platform(
                        id = 1,
                        xBase = screenWidth * 0.30f,
                        yCenter = screenHeight * 0.64f,
                        yRange = 75f,
                        xRange = 0f,
                        speedY = 1.6f,
                        speedX = 0f,
                        width = diskWidth
                    ),
                    Platform(
                        id = 2,
                        xBase = screenWidth * 0.53f,
                        yCenter = screenHeight * 0.54f,
                        yRange = 85f,
                        xRange = 0f,
                        speedY = -1.3f, // moving downwards initially
                        speedX = 0f,
                        width = diskWidth
                    ),
                    Platform(
                        id = 3,
                        xBase = screenWidth * 0.74f,
                        yCenter = screenHeight * 0.43f,
                        yRange = 70f,
                        xRange = 0f,
                        speedY = 1.9f,
                        speedX = 0f,
                        width = diskWidth
                    )
                )
            }
            5 -> {
                // Stage 5: "The Quad Cross Web" (تار ضربدری)
                // 4 wide platforms alternating static horizontal and vertical oscillations for a complex maze.
                listOf(
                    Platform(
                        id = 1,
                        xBase = screenWidth * 0.28f,
                        yCenter = screenHeight * 0.68f,
                        yRange = 45f,
                        xRange = 0f,
                        speedY = 1.4f,
                        speedX = 0f,
                        width = diskWidth - 5f
                    ),
                    Platform(
                        id = 2,
                        xBase = screenWidth * 0.45f,
                        yCenter = screenHeight * 0.58f,
                        yRange = 0f,
                        xRange = 50f,
                        speedY = 0f,
                        speedX = 1.6f,
                        width = diskWidth - 5f
                    ),
                    Platform(
                        id = 3,
                        xBase = screenWidth * 0.62f,
                        yCenter = screenHeight * 0.48f,
                        yRange = 50f,
                        xRange = 0f,
                        speedY = 1.8f,
                        speedX = 0f,
                        width = diskWidth - 5f
                    ),
                    Platform(
                        id = 4,
                        xBase = screenWidth * 0.78f,
                        yCenter = screenHeight * 0.38f,
                        yRange = 0f,
                        xRange = 45f,
                        speedY = 0f,
                        speedX = -2.0f,
                        width = diskWidth - 5f
                    )
                )
            }
            else -> {
                // Stage 6+: "The Orbit Master" (مدار کیهانی)
                // 4 platforms moving diagonally / circularly (fast dual-axis oscillations).
                listOf(
                    Platform(
                        id = 1,
                        xBase = screenWidth * 0.28f,
                        yCenter = screenHeight * 0.68f,
                        yRange = 45f,
                        xRange = 35f,
                        speedY = 1.7f,
                        speedX = 1.5f,
                        width = diskWidth - 10f
                    ),
                    Platform(
                        id = 2,
                        xBase = screenWidth * 0.45f,
                        yCenter = screenHeight * 0.58f,
                        yRange = 50f,
                        xRange = 45f,
                        speedY = 1.9f,
                        speedX = 1.8f,
                        width = diskWidth - 10f
                    ),
                    Platform(
                        id = 3,
                        xBase = screenWidth * 0.62f,
                        yCenter = screenHeight * 0.48f,
                        yRange = 55f,
                        xRange = 40f,
                        speedY = 2.1f,
                        speedX = 2.0f,
                        width = diskWidth - 10f
                    ),
                    Platform(
                        id = 4,
                        xBase = screenWidth * 0.78f,
                        yCenter = screenHeight * 0.38f,
                        yRange = 50f,
                        xRange = 35f,
                        speedY = 2.3f,
                        speedX = 2.2f,
                        width = diskWidth - 10f
                    )
                )
            }
        }

        activeBalls = emptyList()
        platforms = platforms.map { it.copy(isHit = false) }
    }

    fun fireBall(tapX: Float? = null, tapY: Float? = null) {
        if (currentGameState == GameState.LEVEL_WON) return

        totalShots++
        launcherRecoil = 0.6f // strong contraction
        GameSoundPlayer.playShoot()

        val launcherX = screenWidth * 0.12f
        val launcherY = screenHeight * 0.76f

        // Calculate dynamic launching angle from cannon pivot to the tap point
        val angleRad = if (tapX != null && tapY != null) {
            val dx = tapX - launcherX
            val dy = tapY - launcherY
            var angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
            // Restrict angle to realistic upward firing arc (-85 to -15 degrees)
            angleDeg = angleDeg.coerceIn(-85f, -15f)
            launcherAngle = angleDeg
            Math.toRadians(angleDeg.toDouble()).toFloat()
        } else {
            Math.toRadians(launcherAngle.toDouble()).toFloat()
        }

        val speed = 25.5f + level * 0.2f
        val color = ballColors[nextColorIndex % ballColors.size]
        nextColorIndex++

        val newBall = Ball(
            x = launcherX,
            y = launcherY,
            isFired = true,
            vx = (speed * kotlin.math.cos(angleRad)).toFloat(),
            vy = (speed * kotlin.math.sin(angleRad)).toFloat(),
            color = color,
            trail = emptyList()
        )

        activeBalls = activeBalls + newBall
    }

    // Main update loop called at ~60fps
    fun updatePhysics(dt: Float) {
        // Continuous rotation of the decorative top pinwheels
        pinwheelAngle = (pinwheelAngle + 200f * dt) % 360f

        // Slowly recover launcher recoil
        if (launcherRecoil > 0f) {
            launcherRecoil = (launcherRecoil - 4f * dt).coerceAtLeast(0f)
        }

        // 1. Update Platform Oscillations
        platforms.forEach { it.update(dt) }

        // 2. Update Particles life cycles
        val pIterator = particles.iterator()
        while (pIterator.hasNext()) {
            val p = pIterator.next()
            p.x += p.vx
            p.y += p.vy
            // apply gravity to sparks
            if (p.type == "spark") p.vy += 0.4f
            p.life -= 1.8f * dt
            if (p.life <= 0f) {
                pIterator.remove()
            }
        }

        // 3. Update Ball Physics for all active balls in the air
        val updatedBalls = mutableListOf<Ball>()
        
        activeBalls.forEach { originalBall ->
            var b = originalBall
            
            // Apply Gravity to the ball
            val gravity = 0.55f
            val nextVy = b.vy + gravity
            val nextVx = b.vx
            val nextX = b.x + nextVx
            val nextY = b.y + nextVy

            // Add position to trailing path for elegant glow trail effect
            val newTrail = (listOf(Pair(b.x, b.y)) + b.trail).take(12)

            b = b.copy(
                x = nextX,
                y = nextY,
                vx = nextVx,
                vy = nextVy,
                trail = newTrail
            )

            // Check boundaries
            // Left & Right screen bounce
            val radius = b.radius
            var isDead = false
            if (b.x - radius < 0f) {
                b.x = radius
                b.vx = -b.vx * 0.7f
                spawnSparkles(b.x, b.y, b.color)
            } else if (b.x + radius > screenWidth) {
                b.x = screenWidth - radius
                b.vx = -b.vx * 0.7f
                spawnSparkles(b.x, b.y, b.color)
            }

            // Check bottom boundary (missed shot)
            if (b.y - radius > screenHeight) {
                GameSoundPlayer.playMiss()
                isDead = true
            }

            if (!isDead) {
                // Check collision with the 3 sliding platforms
                platforms.forEachIndexed { index, platform ->
                    // Check bounding box intersection
                    val ballBottom = b.y + radius
                    val ballTop = b.y - radius
                    val ballLeft = b.x - radius
                    val ballRight = b.x + radius

                    val platTop = platform.currentY - platform.height / 2f
                    val platBottom = platform.currentY + platform.height / 2f
                    val platLeft = platform.currentX - platform.width / 2f
                    val platRight = platform.currentX + platform.width / 2f

                    // Collision check when ball is moving DOWNWARD
                    if (b.vy > 0f &&
                        ballBottom >= platTop && ballTop <= platBottom &&
                        ballRight >= platLeft && ballLeft <= platRight
                    ) {
                        val canRegisterHit = if (index == 0) {
                            true
                        } else {
                            platforms[index - 1].isHit
                        }

                        if (canRegisterHit && !platform.isHit) {
                            platform.isHit = true
                            spawnSparkles(b.x, platform.currentY - platform.height / 2f, Color(0xFF00E676), count = 12, type = "star")
                        } else {
                            spawnSparkles(b.x, platform.currentY - platform.height / 2f, b.color, count = 8, type = "spark")
                        }

                        GameSoundPlayer.playBounce()

                        // Bounce logic
                        val hitOffset = (b.x - platform.currentX) / (platform.width / 2f)
                        val clampedOffset = hitOffset.coerceIn(-1f, 1f)

                        // Higher bounce strength so ball can jump easily into the bucket!
                        val bounceStrength = -21.5f - (level * 0.15f).coerceAtMost(2.5f)
                        val horizontalSpread = 8.5f
                        
                        b.vy = bounceStrength
                        b.vx = clampedOffset * horizontalSpread
                        b.y = platTop - radius - 2f
                    }
                }

                // Check collision with Bucket (top right)
                val bucketLeft = bucketX - bucketWidth / 2f
                val bucketRight = bucketX + bucketWidth / 2f
                val bucketTop = bucketY - bucketHeight / 2f
                val bucketBottom = bucketY + bucketHeight / 2f

                if (b.x >= bucketLeft && b.x <= bucketRight &&
                    b.y >= bucketTop && b.y <= bucketBottom
                ) {
                    val isSequenceComplete = platforms.all { it.isHit }

                    if (isSequenceComplete) {
                        successesInLevel++
                        // Decrement bucket score by 10
                        score = (score - 10).coerceAtLeast(0)

                        GameSoundPlayer.playBucket()
                        spawnSparkles(bucketX, bucketY, b.color, count = 30, type = "heart")

                        if (score <= 0) {
                            triggerLevelWin()
                            updatedBalls.clear() // clear remaining balls when won
                        }
                        isDead = true
                    } else {
                        // Boing away if platforms not visited
                        b.vy = 4f
                        b.vx = -5f
                        GameSoundPlayer.playTone(220f, 120, "square")
                        spawnSparkles(b.x, b.y, Color.Gray, count = 5)
                    }
                }
            }

            if (!isDead) {
                updatedBalls.add(b)
            }
        }
        
        activeBalls = updatedBalls
    }

    private fun triggerLevelWin() {
        currentGameState = GameState.LEVEL_WON
        GameSoundPlayer.playWin()
        // Massive golden sparkly explosion!
        spawnSparkles(screenWidth / 2f, screenHeight / 2f, Color(0xFFFFD700), count = 50, type = "star")
    }

    fun nextLevel() {
        level++
        score = 0
        resetLevel()
    }

    fun restartCurrentLevel() {
        score = 0
        resetLevel()
    }

    // Sparkle generator for particles
    fun spawnSparkles(x: Float, y: Float, color: Color, count: Int = 8, type: String = "spark") {
        for (i in 0 until count) {
            val angle = Random.nextFloat() * 2.0 * Math.PI
            val speed = 2f + Random.nextFloat() * 6f
            val pVx = (Math.cos(angle) * speed).toFloat()
            val pVy = (Math.sin(angle) * speed).toFloat()
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = pVx,
                    vy = pVy,
                    color = color,
                    size = 6f + Random.nextFloat() * 10f,
                    type = type
                )
            )
        }
    }
}
