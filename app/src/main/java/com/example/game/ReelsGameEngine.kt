package com.example.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.PI
import kotlin.random.Random

// Platform data structure representing the sliding/rotating metallic disks
data class Platform(
    val id: Int,
    var xBase: Float,      // Base X position (center of the rod/axis)
    var yCenter: Float,    // Center Y of oscillation
    var yRange: Float,     // Amplitude of vertical oscillation
    var xRange: Float,     // Amplitude of horizontal shifting
    var speedY: Float,     // Frequency of vertical movement
    var speedX: Float,     // Frequency of horizontal drift
    var timeY: Float = Random.nextFloat() * 10f,
    var timeX: Float = Random.nextFloat() * 10f,
    var width: Float = 140f,
    var height: Float = 30f,
    var currentX: Float = 0f,
    var currentY: Float = 0f,
    var isHit: Boolean = false, // Tracked to ensure sequential platforming
    
    // UNIQUE GAMEPLAY MECHANICS:
    var isForbidden: Boolean = false,     // Forbidden red obstacle
    var rotationSpeed: Float = 0f,         // Rotation speed (rad/sec)
    var currentAngle: Float = 0f,          // Visual rotation angle
    var disappearPeriod: Float = 0f,       // Periodic fade period (seconds)
    var disappearOffset: Float = 0f,       // Time offset for periodic disappear
    var circularRadius: Float = 0f,        // Circular path orbit radius
    var circularSpeed: Float = 0f,         // Circular orbit frequency
    var currentDisappeared: Boolean = false // Whether it is currently invisible/inactive
) {
    fun update(dt: Float) {
        timeY += speedY * dt
        timeX += speedX * dt
        
        // Circular orbit or traditional oscillation
        if (circularRadius > 0f) {
            currentX = xBase + cos(timeX) * circularRadius
            currentY = yCenter + sin(timeY) * circularRadius
        } else {
            currentY = yCenter + sin(timeY) * yRange
            currentX = xBase + sin(timeX) * xRange
        }
        
        // Dynamic rotation update
        if (rotationSpeed != 0f) {
            currentAngle = (currentAngle + rotationSpeed * dt) % (2f * PI.toFloat())
        }
        
        // Periodic disappear check
        if (disappearPeriod > 0f) {
            val cycle = (timeY + disappearOffset) % disappearPeriod
            currentDisappeared = cycle < disappearPeriod * 0.45f // Disappeared for 45% of cycle
        } else {
            currentDisappeared = false
        }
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
    LEVEL_WON,
    GAME_OVER
}

enum class ScreenState {
    LOADER,
    MENU,
    PLAYING
}

class ReelsGameEngine {
    // Game state variables
    var currentScreen by mutableStateOf(ScreenState.LOADER)
    var level by mutableStateOf(1)
    var score by mutableStateOf(40) // Score counts down to 0
    var totalShots by mutableStateOf(0)
    var successesInLevel by mutableStateOf(0)
    var currentGameState by mutableStateOf(GameState.PLAYING)
    
    // Mute status (synchronized with GameSoundPlayer)
    private var _isMuted by mutableStateOf(false)
    var isMuted: Boolean
        get() = _isMuted
        set(value) {
            _isMuted = value
            GameSoundPlayer.setMuted(value)
        }

    // Shot limits and Pause state
    var maxShotsInLevel by mutableStateOf(15)
    var remainingShotsInLevel by mutableStateOf(15)
    var isPaused by mutableStateOf(false)

    // Current wind force (0 means no wind)
    var windX by mutableStateOf(0f)

    // Dynamic haptic feedback trigger callback
    var onHapticFeedback: (() -> Unit)? = null

    // Layout boundaries
    var screenWidth = 1080f
    var screenHeight = 1920f

    // Visual states
    var pinwheelAngle by mutableStateOf(0f)
    var launcherRecoil by mutableStateOf(0f)
    var launcherAngle by mutableStateOf(-62f)

    // Active entities lists
    var activeBalls by mutableStateOf(emptyList<Ball>())
    var platforms by mutableStateOf(emptyList<Platform>())
    var particles = mutableListOf<Particle>()

    var nextColorIndex = 0

    // Bucket position/size variables
    var bucketX by mutableStateOf(0f)
    var bucketY by mutableStateOf(0f)
    var bucketBaseX = 0f
    var bucketTime = 0f
    var bucketSpeed = 1.0f
    var bucketRangeX = 0f
    val bucketWidth = 160f
    val bucketHeight = 140f

    init {
        isMuted = GameSoundPlayer.isMuted()
        resetLevel()
    }

    // Dynamic level configurations
    fun resetLevel() {
        successesInLevel = 0
        currentGameState = GameState.PLAYING
        score = 40
        isPaused = false
        activeBalls = emptyList()
        
        // Define shot limits based on difficulty
        maxShotsInLevel = when {
            level == 1 -> 15
            level == 2 -> 15
            level == 3 -> 12
            level == 4 -> 12
            level == 5 -> 12
            level <= 8 -> 10
            level <= 12 -> 8
            else -> 6
        }
        remainingShotsInLevel = maxShotsInLevel

        // Dynamic disk width decreases as game gets harder
        val diskWidth = (185f - (level - 1) * 6f).coerceAtLeast(115f)
        
        // Set up wind and bucket motion for specific challenges
        windX = when (level) {
            6 -> 1.5f   // Mild right wind
            11 -> -2.2f  // Medium left wind
            14 -> 3.2f   // Strong right wind
            else -> 0f
        }

        bucketBaseX = screenWidth * 0.82f
        bucketTime = 0f
        bucketRangeX = if (level >= 9) 110f else 0f
        bucketSpeed = 1.0f + (level - 9) * 0.12f

        // Design at least 15 handcrafted unique stages with varied physical concepts
        platforms = when (level) {
            1 -> {
                // Stage 1: "The Gentle Twin Step" - 2 wide platforms, slow oscillation
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.36f, yCenter = screenHeight * 0.65f, yRange = 25f, xRange = 0f, speedY = 0.8f, speedX = 0f, width = diskWidth + 35f),
                    Platform(id = 2, xBase = screenWidth * 0.64f, yCenter = screenHeight * 0.52f, yRange = 30f, xRange = 0f, speedY = 1.0f, speedX = 0f, width = diskWidth + 20f)
                )
            }
            2 -> {
                // Stage 2: "The Zig-Zag Cascade" - 3 platforms, alternating vertical movement
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.32f, yCenter = screenHeight * 0.65f, yRange = 35f, xRange = 0f, speedY = 1.1f, speedX = 0f, width = diskWidth + 15f),
                    Platform(id = 2, xBase = screenWidth * 0.58f, yCenter = screenHeight * 0.53f, yRange = 40f, xRange = 0f, speedY = 1.3f, speedX = 0f, width = diskWidth + 10f),
                    Platform(id = 3, xBase = screenWidth * 0.44f, yCenter = screenHeight * 0.41f, yRange = 35f, xRange = 0f, speedY = 1.4f, speedX = 0f, width = diskWidth + 10f)
                )
            }
            3 -> {
                // Stage 3: "The Wave Sinker" - 3 platforms with horizontal swaying drift
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.33f, yCenter = screenHeight * 0.65f, yRange = 0f, xRange = 45f, speedY = 0f, speedX = 1.3f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.54f, yCenter = screenHeight * 0.54f, yRange = 0f, xRange = 55f, speedY = 0f, speedX = -1.5f, width = diskWidth),
                    Platform(id = 3, xBase = screenWidth * 0.74f, yCenter = screenHeight * 0.44f, yRange = 0f, xRange = 45f, speedY = 0f, speedX = 1.7f, width = diskWidth)
                )
            }
            4 -> {
                // Stage 4: "The High-Low Elevator" - 3 platforms moving vertical yoyo offset
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.30f, yCenter = screenHeight * 0.64f, yRange = 75f, xRange = 0f, speedY = 1.5f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.53f, yCenter = screenHeight * 0.54f, yRange = 85f, xRange = 0f, speedY = -1.2f, speedX = 0f, width = diskWidth),
                    Platform(id = 3, xBase = screenWidth * 0.74f, yCenter = screenHeight * 0.43f, yRange = 70f, xRange = 0f, speedY = 1.8f, speedX = 0f, width = diskWidth)
                )
            }
            5 -> {
                // Stage 5: "The Rotating Turbine" - First introduction of rotating platforms
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.32f, yCenter = screenHeight * 0.65f, yRange = 30f, xRange = 0f, speedY = 1.2f, speedX = 0f, width = diskWidth, rotationSpeed = 1.0f),
                    Platform(id = 2, xBase = screenWidth * 0.55f, yCenter = screenHeight * 0.53f, yRange = 40f, xRange = 0f, speedY = -1.4f, speedX = 0f, width = diskWidth, rotationSpeed = -1.2f),
                    Platform(id = 3, xBase = screenWidth * 0.74f, yCenter = screenHeight * 0.42f, yRange = 30f, xRange = 0f, speedY = 1.6f, speedX = 0f, width = diskWidth)
                )
            }
            6 -> {
                // Stage 6: "The Windy Corridor" - Introduction of constant wind force (1.5f right)
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.28f, yCenter = screenHeight * 0.66f, yRange = 40f, xRange = 0f, speedY = 1.3f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.50f, yCenter = screenHeight * 0.54f, yRange = 0f, xRange = 50f, speedY = 0f, speedX = 1.5f, width = diskWidth),
                    Platform(id = 3, xBase = screenWidth * 0.70f, yCenter = screenHeight * 0.43f, yRange = 40f, xRange = 0f, speedY = 1.7f, speedX = 0f, width = diskWidth)
                )
            }
            7 -> {
                // Stage 7: "The Ghostly Bridges" - Platforms that periodically disappear/fade out
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.30f, yCenter = screenHeight * 0.65f, yRange = 25f, xRange = 0f, speedY = 1.1f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.55f, yCenter = screenHeight * 0.53f, yRange = 35f, xRange = 0f, speedY = 1.4f, speedX = 0f, width = diskWidth, disappearPeriod = 3.2f, disappearOffset = 0f),
                    Platform(id = 3, xBase = screenWidth * 0.76f, yCenter = screenHeight * 0.42f, yRange = 25f, xRange = 0f, speedY = 1.6f, speedX = 0f, width = diskWidth, disappearPeriod = 3.2f, disappearOffset = 1.6f)
                )
            }
            8 -> {
                // Stage 8: "The Orbiting Sentinel" - Platforms moving in perfect full circular paths
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.32f, yCenter = screenHeight * 0.65f, yRange = 0f, xRange = 40f, speedY = 0f, speedX = 1.2f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.54f, yCenter = screenHeight * 0.52f, yRange = 1.4f, xRange = 1.4f, speedY = 1.4f, speedX = 1.4f, width = diskWidth, circularRadius = 60f, circularSpeed = 1.4f),
                    Platform(id = 3, xBase = screenWidth * 0.76f, yCenter = screenHeight * 0.41f, yRange = 30f, xRange = 0f, speedY = 1.6f, speedX = 0f, width = diskWidth)
                )
            }
            9 -> {
                // Stage 9: "The Swaying Goal" - Introduction of moving bucket target (bucketRangeX = 110f)
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.30f, yCenter = screenHeight * 0.66f, yRange = 35f, xRange = 0f, speedY = 1.3f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.52f, yCenter = screenHeight * 0.54f, yRange = 0f, xRange = 45f, speedY = 0f, speedX = -1.6f, width = diskWidth),
                    Platform(id = 3, xBase = screenWidth * 0.72f, yCenter = screenHeight * 0.43f, yRange = 35f, xRange = 0f, speedY = 1.8f, speedX = 0f, width = diskWidth)
                )
            }
            10 -> {
                // Stage 10: "The Red Zone Obstacle" - Introduction of forbidden red platform obstacles
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.32f, yCenter = screenHeight * 0.68f, yRange = 30f, xRange = 0f, speedY = 1.2f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.50f, yCenter = screenHeight * 0.56f, yRange = 0f, xRange = 60f, speedY = 0f, speedX = 1.6f, width = diskWidth, isForbidden = true),
                    Platform(id = 3, xBase = screenWidth * 0.68f, yCenter = screenHeight * 0.45f, yRange = 30f, xRange = 0f, speedY = 1.8f, speedX = 0f, width = diskWidth)
                )
            }
            11 -> {
                // Stage 11: "Tornado Spin" - Strong left wind + circular orbit platforms
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.30f, yCenter = screenHeight * 0.66f, yRange = 35f, xRange = 0f, speedY = 1.4f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.52f, yCenter = screenHeight * 0.53f, yRange = 1.6f, xRange = 1.6f, speedY = 1.6f, speedX = 1.6f, width = diskWidth - 10f, circularRadius = 65f, circularSpeed = 1.6f),
                    Platform(id = 3, xBase = screenWidth * 0.74f, yCenter = screenHeight * 0.42f, yRange = 35f, xRange = 0f, speedY = 1.9f, speedX = 0f, width = diskWidth)
                )
            }
            12 -> {
                // Stage 12: "The Double Ghost Mirage" - Multiple disappearing platforms
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.28f, yCenter = screenHeight * 0.68f, yRange = 35f, xRange = 0f, speedY = 1.3f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.48f, yCenter = screenHeight * 0.56f, yRange = 40f, xRange = 0f, speedY = 1.5f, speedX = 0f, width = diskWidth - 10f, disappearPeriod = 2.8f, disappearOffset = 0f),
                    Platform(id = 3, xBase = screenWidth * 0.68f, yCenter = screenHeight * 0.45f, yRange = 40f, xRange = 0f, speedY = 1.7f, speedX = 0f, width = diskWidth - 10f, disappearPeriod = 2.8f, disappearOffset = 1.4f),
                    Platform(id = 4, xBase = screenWidth * 0.82f, yCenter = screenHeight * 0.36f, yRange = 30f, xRange = 0f, speedY = 1.9f, speedX = 0f, width = diskWidth)
                )
            }
            13 -> {
                // Stage 13: "Industrial Gear Trap" - Rotating platforms, moving bucket + forbidden center platform
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.30f, yCenter = screenHeight * 0.68f, yRange = 30f, xRange = 0f, speedY = 1.4f, speedX = 0f, width = diskWidth, rotationSpeed = 1.5f),
                    Platform(id = 2, xBase = screenWidth * 0.48f, yCenter = screenHeight * 0.57f, yRange = 0f, xRange = 65f, speedY = 0f, speedX = -1.8f, width = diskWidth, isForbidden = true),
                    Platform(id = 3, xBase = screenWidth * 0.66f, yCenter = screenHeight * 0.46f, yRange = 30f, xRange = 0f, speedY = 1.8f, speedX = 0f, width = diskWidth, rotationSpeed = -1.5f),
                    Platform(id = 4, xBase = screenWidth * 0.80f, yCenter = screenHeight * 0.36f, yRange = 0f, xRange = 50f, speedY = 0f, speedX = 2.0f, width = diskWidth)
                )
            }
            14 -> {
                // Stage 14: "Hurricane Madness" - Strong right wind + moving bucket + multiple moving structures
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.28f, yCenter = screenHeight * 0.68f, yRange = 40f, xRange = 0f, speedY = 1.5f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.46f, yCenter = screenHeight * 0.56f, yRange = 1.8f, xRange = 1.8f, speedY = 1.8f, speedX = 1.8f, width = diskWidth - 15f, circularRadius = 70f, circularSpeed = 1.8f),
                    Platform(id = 3, xBase = screenWidth * 0.64f, yCenter = screenHeight * 0.45f, yRange = 40f, xRange = 0f, speedY = 1.9f, speedX = 0f, width = diskWidth, rotationSpeed = 1.6f),
                    Platform(id = 4, xBase = screenWidth * 0.80f, yCenter = screenHeight * 0.35f, yRange = 0f, xRange = 55f, speedY = 0f, speedX = -2.2f, width = diskWidth)
                )
            }
            15 -> {
                // Stage 15: "The Ultimate Gauntlet" - 5 platforms with disappearing, rotating, circular, and forbidden structures!
                listOf(
                    Platform(id = 1, xBase = screenWidth * 0.26f, yCenter = screenHeight * 0.70f, yRange = 25f, xRange = 0f, speedY = 1.2f, speedX = 0f, width = diskWidth),
                    Platform(id = 2, xBase = screenWidth * 0.42f, yCenter = screenHeight * 0.60f, yRange = 0f, xRange = 50f, speedY = 0f, speedX = 1.6f, width = diskWidth, isForbidden = true),
                    Platform(id = 3, xBase = screenWidth * 0.58f, yCenter = screenHeight * 0.50f, yRange = 30f, xRange = 0f, speedY = 1.5f, speedX = 0f, width = diskWidth - 10f, disappearPeriod = 2.5f, disappearOffset = 0f),
                    Platform(id = 4, xBase = screenWidth * 0.72f, yCenter = screenHeight * 0.40f, yRange = 1.7f, xRange = 1.7f, speedY = 1.7f, speedX = 1.7f, width = diskWidth - 10f, circularRadius = 55f, circularSpeed = 1.7f),
                    Platform(id = 5, xBase = screenWidth * 0.84f, yCenter = screenHeight * 0.32f, yRange = 25f, xRange = 0f, speedY = 1.9f, speedX = 0f, width = diskWidth, rotationSpeed = 1.8f)
                )
            }
            else -> {
                // Procedural Generation with Validation for Level > 15
                var generatedList = emptyList<Platform>()
                var attempts = 0
                val numPlatforms = if (level < 20) 4 else 5
                
                while (attempts < 100) {
                    val list = mutableListOf<Platform>()
                    for (i in 0 until numPlatforms) {
                        val id = i + 1
                        val yMin = screenHeight * 0.36f
                        val yMax = screenHeight * 0.70f
                        val yCenter = yMax - i * ((yMax - yMin) / (numPlatforms - 1))
                        val xBase = screenWidth * (0.28f + Random.nextFloat() * 0.44f)
                        
                        val moveType = (0..5).random()
                        var yRange = 0f
                        var xRange = 0f
                        var speedY = 0f
                        var speedX = 0f
                        var rotSpeed = 0f
                        var dispPeriod = 0f
                        var circRadius = 0f
                        var circSpeed = 0f
                        var forbidden = false
                        
                        val speedMult = 1f + (level - 15) * 0.04f
                        
                        when (moveType) {
                            1 -> {
                                yRange = 30f + Random.nextFloat() * 45f
                                speedY = (1.0f + Random.nextFloat() * 1.0f) * speedMult
                            }
                            2 -> {
                                xRange = 30f + Random.nextFloat() * 55f
                                speedX = (1.0f + Random.nextFloat() * 1.0f) * speedMult
                            }
                            3 -> {
                                circRadius = 40f + Random.nextFloat() * 30f
                                circSpeed = (1.0f + Random.nextFloat() * 0.8f) * speedMult
                                speedX = circSpeed
                                speedY = circSpeed
                            }
                            4 -> {
                                rotSpeed = (0.8f + Random.nextFloat() * 1.2f) * speedMult
                            }
                            5 -> {
                                dispPeriod = 2.4f + Random.nextFloat() * 1.6f
                                yRange = 20f
                                speedY = 1.0f
                            }
                        }
                        
                        if (id == 2 && Random.nextFloat() < 0.28f) {
                            forbidden = true
                        }
                        
                        list.add(
                            Platform(
                                id = id,
                                xBase = xBase,
                                yCenter = yCenter,
                                yRange = yRange,
                                xRange = xRange,
                                speedY = speedY,
                                speedX = speedX,
                                width = diskWidth,
                                height = 30f,
                                isForbidden = forbidden,
                                rotationSpeed = rotSpeed,
                                disappearPeriod = dispPeriod,
                                disappearOffset = Random.nextFloat() * 5f,
                                circularRadius = circRadius,
                                circularSpeed = circSpeed
                            )
                        )
                    }
                    
                    // Validate path from Platform 1 -> ... -> Platform N -> Bucket
                    var isValid = true
                    for (i in 0 until list.size - 1) {
                        val p1 = list[i]
                        val p2 = list[i + 1]
                        val dy = p1.yCenter - p2.yCenter
                        val dx = abs(p1.xBase - p2.xBase)
                        if (dy > 360f || dx > 460f) {
                            isValid = false
                            break
                        }
                    }
                    
                    val lastP = list.last()
                    val bucketXLocal = screenWidth * 0.82f
                    val bucketYLocal = screenHeight * 0.36f
                    val dyBucket = lastP.yCenter - bucketYLocal
                    val dxBucket = abs(lastP.xBase - bucketXLocal)
                    if (dyBucket > 360f || dxBucket > 460f) {
                        isValid = false
                    }
                    
                    if (isValid) {
                        generatedList = list
                        break
                    }
                    attempts++
                }
                
                if (generatedList.isEmpty()) {
                    generatedList = listOf(
                        Platform(id = 1, xBase = screenWidth * 0.35f, yCenter = screenHeight * 0.65f, yRange = 30f, xRange = 0f, speedY = 1.2f, speedX = 0f, width = diskWidth),
                        Platform(id = 2, xBase = screenWidth * 0.55f, yCenter = screenHeight * 0.52f, yRange = 30f, xRange = 0f, speedY = 1.2f, speedX = 0f, width = diskWidth),
                        Platform(id = 3, xBase = screenWidth * 0.75f, yCenter = screenHeight * 0.40f, yRange = 30f, xRange = 0f, speedY = 1.2f, speedX = 0f, width = diskWidth)
                    )
                }
                generatedList
            }
        }

        platforms = platforms.map { it.copy(isHit = false) }
    }

    fun fireBall(tapX: Float? = null, tapY: Float? = null) {
        if (currentGameState != GameState.PLAYING || isPaused) return
        if (remainingShotsInLevel <= 0) return

        remainingShotsInLevel--
        totalShots++
        launcherRecoil = 0.6f
        GameSoundPlayer.playShoot()

        val launcherX = screenWidth * 0.12f
        val launcherY = screenHeight * 0.76f

        val angleRad = if (tapX != null && tapY != null) {
            val dx = tapX - launcherX
            val dy = tapY - launcherY
            var angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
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

    // Main physical update loop
    fun updatePhysics(dt: Float) {
        if (isPaused) return

        // Continuous pinwheel gear rotation
        pinwheelAngle = (pinwheelAngle + 200f * dt) % 360f

        // Recover launcher recoil
        if (launcherRecoil > 0f) {
            launcherRecoil = (launcherRecoil - 4f * dt).coerceAtLeast(0f)
        }

        // Update bucket horizontal oscillation
        if (bucketRangeX > 0f) {
            bucketTime += bucketSpeed * dt
            bucketX = bucketBaseX + sin(bucketTime) * bucketRangeX
        } else {
            bucketX = screenWidth * 0.82f
        }

        // 1. Update Platform Oscillations
        platforms.forEach { it.update(dt) }

        // Normalization scale based on reference frame rate of 60fps
        val timeScale = dt * 60f

        // 2. Update Particles with frame rate scaling
        val pIterator = particles.iterator()
        while (pIterator.hasNext()) {
            val p = pIterator.next()
            p.x += p.vx * timeScale
            p.y += p.vy * timeScale
            if (p.type == "spark") p.vy += 0.4f * timeScale
            p.life -= 1.8f * dt
            if (p.life <= 0f) {
                pIterator.remove()
            }
        }

        // 3. Update Ball Physics
        val updatedBalls = mutableListOf<Ball>()
        
        activeBalls.forEach { originalBall ->
            var b = originalBall
            
            val gravity = 0.55f
            val nextVy = b.vy + gravity * timeScale
            val nextVx = b.vx + windX * 0.05f * timeScale
            val nextX = b.x + nextVx * timeScale
            val nextY = b.y + nextVy * timeScale

            val newTrail = (listOf(Pair(b.x, b.y)) + b.trail).take(12)

            b = b.copy(
                x = nextX,
                y = nextY,
                vx = nextVx,
                vy = nextVy,
                trail = newTrail
            )

            // Screen boundary check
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

            // Fall below screen limit
            if (b.y - radius > screenHeight) {
                GameSoundPlayer.playMiss()
                isDead = true
            }

            if (!isDead) {
                // Platform hit checking
                platforms.forEachIndexed { index, platform ->
                    if (platform.currentDisappeared) return@forEachIndexed

                    val ballBottom = b.y + radius
                    val ballTop = b.y - radius
                    val ballLeft = b.x - radius
                    val ballRight = b.x + radius

                    val platTop = platform.currentY - platform.height / 2f
                    val platBottom = platform.currentY + platform.height / 2f
                    val platLeft = platform.currentX - platform.width / 2f
                    val platRight = platform.currentX + platform.width / 2f

                    // Collision checking (when ball is moving downwards)
                    if (b.vy > 0f &&
                        ballBottom >= platTop && ballTop <= platBottom &&
                        ballRight >= platLeft && ballLeft <= platRight
                    ) {
                        onHapticFeedback?.invoke()

                        if (platform.isForbidden) {
                            // Penalty for forbidden platform
                            score = (score + 10).coerceAtMost(40)
                            GameSoundPlayer.playMiss()
                            spawnSparkles(b.x, platform.currentY, Color.Red, count = 18, type = "spark")
                            
                            // Bounce off aggressively
                            b.vy = -14f
                            b.vx = -b.vx * 1.1f
                            b.y = platTop - radius - 2f
                            return@forEachIndexed
                        }

                        val canRegisterHit = if (index == 0) {
                            true
                        } else {
                            platforms[index - 1].isHit
                        }

                        if (canRegisterHit && !platform.isHit) {
                            platform.isHit = true
                            spawnSparkles(b.x, platform.currentY - platform.height / 2f, Color(0xFF00E676), count = 14, type = "star")
                        } else {
                            spawnSparkles(b.x, platform.currentY - platform.height / 2f, b.color, count = 8, type = "spark")
                        }

                        GameSoundPlayer.playBounce()

                        val hitOffset = (b.x - platform.currentX) / (platform.width / 2f)
                        val clampedOffset = hitOffset.coerceIn(-1f, 1f)

                        // Highly responsive physical bounce strength
                        val bounceStrength = -21.5f - (level * 0.15f).coerceAtMost(2.5f)
                        val horizontalSpread = 8.5f
                        
                        b.vy = bounceStrength
                        b.vx = clampedOffset * horizontalSpread
                        b.y = platTop - radius - 2f
                    }
                }

                // Bucket hit checking
                val bucketLeft = bucketX - bucketWidth / 2f
                val bucketRight = bucketX + bucketWidth / 2f
                val bucketTop = bucketY - bucketHeight / 2f
                val bucketBottom = bucketY + bucketHeight / 2f

                if (b.x >= bucketLeft && b.x <= bucketRight &&
                    b.y >= bucketTop && b.y <= bucketBottom
                ) {
                    onHapticFeedback?.invoke()
                    val isSequenceComplete = platforms.filter { !it.isForbidden }.all { it.isHit }

                    if (isSequenceComplete) {
                        successesInLevel++
                        score = (score - 10).coerceAtLeast(0)

                        GameSoundPlayer.playBucket()
                        spawnSparkles(bucketX, bucketY, b.color, count = 30, type = "heart")

                        if (score <= 0) {
                            triggerLevelWin()
                            updatedBalls.clear()
                        }
                        isDead = true
                    } else {
                        // Push away if sequence is not yet complete
                        b.vy = 4f
                        b.vx = -5f
                        GameSoundPlayer.playTone(220f, 120, "square")
                        spawnSparkles(b.x, b.y, Color.Gray, count = 6)
                    }
                }
            }

            if (!isDead) {
                updatedBalls.add(b)
            }
        }
        
        activeBalls = updatedBalls

        // Check for Game Over: no shots left, no balls in the air, and goal not reached
        if (remainingShotsInLevel <= 0 && activeBalls.isEmpty() && score > 0 && currentGameState == GameState.PLAYING) {
            currentGameState = GameState.GAME_OVER
            GameSoundPlayer.playMiss()
        }
    }

    private fun triggerLevelWin() {
        currentGameState = GameState.LEVEL_WON
        GameSoundPlayer.playWin()
        onHapticFeedback?.invoke()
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

    // Particle effect generation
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
