package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import android.content.Context
import com.example.ui.theme.VazirmatnFontFamily
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsGameScreen(
    modifier: Modifier = Modifier,
    engine: ReelsGameEngine = remember { ReelsGameEngine() }
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("BounceGamePrefs", Context.MODE_PRIVATE) }
    var unlockedLevel by remember { mutableStateOf(sharedPrefs.getInt("unlocked_level", 1)) }
    var bestScores by remember {
        mutableStateOf(
            (1..15).associateWith { lvl ->
                sharedPrefs.getInt("best_score_level_$lvl", 0)
            }
        )
    }

    LaunchedEffect(unlockedLevel) {
        if (engine.level < unlockedLevel) {
            engine.level = unlockedLevel
            engine.resetLevel()
        }
    }

    LaunchedEffect(engine.currentGameState) {
        if (engine.currentGameState == GameState.LEVEL_WON) {
            val lvl = engine.level
            val shots = engine.totalShots
            val currentBest = bestScores[lvl] ?: 0
            if (currentBest == 0 || shots < currentBest) {
                sharedPrefs.edit().putInt("best_score_level_$lvl", shots).apply()
                bestScores = bestScores + (lvl to shots)
            }
            if (lvl == unlockedLevel && unlockedLevel < 15) {
                val nextLvl = unlockedLevel + 1
                sharedPrefs.edit().putInt("unlocked_level", nextLvl).apply()
                unlockedLevel = nextLvl
            }
        }
    }

    val haptic = LocalHapticFeedback.current
    DisposableEffect(engine) {
        engine.onHapticFeedback = {
            try {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } catch (e: Exception) {
                // Graceful fallback
            }
        }
        onDispose {
            engine.onHapticFeedback = null
        }
    }

    // 60FPS Game loop timer using standard withFrameMillis
    LaunchedEffect(key1 = true) {
        var lastTime = System.nanoTime()
        while (true) {
            withFrameNanos { frameTimeNanos ->
                val elapsedSeconds = ((frameTimeNanos - lastTime) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastTime = frameTimeNanos
                engine.updatePhysics(elapsedSeconds)
            }
        }
    }

    // Responsive adaptation: center on large tablet screens in a 9:16 frame
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 520.dp) // standard mobile aspect ratio container
                .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                .background(
                    when (engine.level) {
                        1 -> Color(0xFFE8F5E9) // Soft Green
                        2 -> Color(0xFFF3E5F5) // Soft Purple
                        3 -> Color(0xFFFFF3E0) // Soft Orange / Peach
                        4 -> Color(0xFFE3F2FD) // Soft Blue
                        5 -> Color(0xFFE0F7FA) // Soft Teal
                        6 -> Color(0xFFFCE4EC) // Soft Rose
                        else -> Color(0xFFECEFF1) // Soft Slate Gray
                    }
                ) // Soft background matching the active level
                .onSizeChanged { size ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (w > 0f && h > 0f && (engine.screenWidth != w || engine.screenHeight != h)) {
                        engine.screenWidth = w
                        engine.screenHeight = h
                        engine.resetLevel()
                    }
                }
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                when (engine.currentScreen) {
                    ScreenState.LOADER -> {
                        LoaderScreen(engine = engine, onLoadingComplete = {
                            engine.currentScreen = ScreenState.MENU
                        })
                    }
                    ScreenState.MENU -> {
                        MenuScreen(
                            engine = engine,
                            unlockedLevel = unlockedLevel,
                            bestScores = bestScores,
                            onUnlockedLevelChanged = { unlockedLevel = it },
                            onBestScoresChanged = { bestScores = it },
                            onStartGame = {
                                engine.currentScreen = ScreenState.PLAYING
                            }
                        )
                    }
                    ScreenState.PLAYING -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                // Tap interaction: click directly on the shooter to fire!
                                detectTapGestures { offset ->
                                    val launcherX = engine.screenWidth * 0.12f
                                    val launcherY = engine.screenHeight * 0.76f
                                    val dx = offset.x - launcherX
                                    val dy = offset.y - launcherY
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                    
                                    if (dist < 150f) { // Touch target radius for launcher
                                        engine.fireBall()
                                    } else {
                                        val angleRad = kotlin.math.atan2(dy, dx)
                                        val angleDegrees = Math.toDegrees(angleRad.toDouble()).toFloat()
                                        engine.launcherAngle = angleDegrees.coerceIn(-135f, 5f)
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                // Drag interaction: dragging rotates/aims the cannon!
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val offset = change.position
                                    val launcherX = engine.screenWidth * 0.12f
                                    val launcherY = engine.screenHeight * 0.76f
                                    val dx = offset.x - launcherX
                                    val dy = offset.y - launcherY
                                    val angleRad = kotlin.math.atan2(dy, dx)
                                    val angleDegrees = Math.toDegrees(angleRad.toDouble()).toFloat()
                                    engine.launcherAngle = angleDegrees.coerceIn(-135f, 5f)
                                }
                            }
                    ) {
                        // 1. GAME PLAYFIELD & CANVAS RENDERING
                        GamePlayfieldCanvas(engine = engine)

                        // SCORE COUNTDOWN DIRECTLY UNDER THE CUP (MATCHING THE REFERENCE IMAGE EXACTLY!)
                        if (engine.bucketX > 0f && engine.bucketY > 0f) {
                            val xDp = with(density) { engine.bucketX.toDp() }
                            val yDp = with(density) { (engine.bucketY + 50f).toDp() }
                            Box(
                                modifier = Modifier
                                    .offset(x = xDp - 50.dp, y = yDp)
                                    .width(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${engine.score}",
                                    color = Color(0xFF3E2723), // Dark wood brown / black
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.SansSerif,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // 2. RETRO OUTLINED BOLD "LEVEL" HEADER
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            LevelLabelWithOutline(level = engine.level)
                        }

                        // WIND FORCE INDICATOR (TOP CENTER, BELOW LEVEL LABEL)
                        if (engine.windX != 0f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 105.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.65f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.TrendingFlat,
                                            contentDescription = "Wind Direction",
                                            tint = Color(0xFF00E676),
                                            modifier = Modifier
                                                .size(16.dp)
                                                .graphicsLayer(rotationZ = if (engine.windX > 0f) 0f else 180f)
                                        )
                                        Text(
                                            text = "جریان هوا: ${if (engine.windX > 0f) "به راست" else "به چپ"} (${abs(engine.windX)})",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = VazirmatnFontFamily
                                        )
                                    }
                                }
                            }
                        }

                        // SCORE & SHOTS HUD (TOP START / LEFT)
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 110.dp, start = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.wrapContentSize()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "هدف نهایی: ${engine.score}",
                                        color = Color(0xFFFFD600),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = VazirmatnFontFamily
                                    )
                                    Text(
                                        text = "شات‌ها: ${engine.remainingShotsInLevel}/${engine.maxShotsInLevel}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = VazirmatnFontFamily
                                    )
                                    val sequenceComplete = engine.platforms.filter { !it.isForbidden }.all { it.isHit }
                                    Text(
                                        text = if (sequenceComplete) "سبد باز است! 🔓" else "سکوها را فعال کنید 🔒",
                                        color = if (sequenceComplete) Color(0xFF00E676) else Color(0xFFEF5350),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = VazirmatnFontFamily
                                    )
                                }
                            }
                        }

                        // 3. BACK TO MENU, MUTE & PAUSE BUTTONS ROW (TOP START CORNER)
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    engine.currentScreen = ScreenState.MENU
                                    engine.resetLevel()
                                    GameSoundPlayer.playTone(440f, 150, "sine")
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF5350)) // Elegant red back-to-menu button
                                    .border(2.dp, Color(0xFFC62828), CircleShape)
                                    .testTag("back_to_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = stringResource(id = com.example.R.string.menu_choose_level),
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            var isMuted by remember { mutableStateOf(GameSoundPlayer.isMuted()) }
                            IconButton(
                                onClick = {
                                    GameSoundPlayer.toggleMute()
                                    isMuted = GameSoundPlayer.isMuted()
                                    engine.isMuted = isMuted
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isMuted) Color(0xFF757575) else Color(0xFF00E676)) // Gray when muted, green when unmuted
                                    .border(2.dp, if (isMuted) Color(0xFF424242) else Color(0xFF004D40), CircleShape)
                                    .testTag("mute_unmute_button")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = stringResource(id = if (isMuted) com.example.R.string.unmute else com.example.R.string.mute),
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    engine.isPaused = !engine.isPaused
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0288D1)) // Blue pause button
                                    .border(2.dp, Color(0xFF01579B), CircleShape)
                                    .testTag("pause_game_button")
                            ) {
                                Icon(
                                    imageVector = if (engine.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = "Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        // 4. RIGHT CONTROLS: Three Green Circular Buttons Stacked Vertically
                        RightControlsStack(engine = engine)

                        // 5. LEVEL COMPLETE SUCCESS MODAL OVERLAY
                        if (engine.currentGameState == GameState.LEVEL_WON) {
                            LevelWonOverlay(
                                level = engine.level,
                                onNextLevel = { engine.nextLevel() },
                                onReplay = { engine.restartCurrentLevel() }
                            )
                        }

                        // 6. GAME OVER OVERLAY
                        if (engine.currentGameState == GameState.GAME_OVER) {
                            GameOverOverlay(
                                onRetry = { engine.restartCurrentLevel() },
                                onExit = {
                                    engine.currentScreen = ScreenState.MENU
                                    engine.resetLevel()
                                }
                            )
                        }

                        // 7. PAUSE OVERLAY
                        if (engine.isPaused) {
                            PauseMenuOverlay(
                                onResume = { engine.isPaused = false },
                                onRestart = { engine.restartCurrentLevel() },
                                onExit = {
                                    engine.currentScreen = ScreenState.MENU
                                    engine.resetLevel()
                                }
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun GamePlayfieldCanvas(engine: ReelsGameEngine) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .testTag("game_canvas")
    ) {
        // Set dynamic bucket positions to the top-right matching the image
        engine.bucketX = size.width * 0.86f
        engine.bucketY = size.height * 0.36f

        // A. DRAW SEAMLESS LIGHT-YELLOW DIAMOND GEOMETRIC PATTERN
        drawDiamondPattern()

        // B. DRAW TWO SPINNING GRAY GEARS / SAWS IN TOP CENTER (TIRE-STYLE WHEELS IN REFERENCE IMAGE)
        drawSawBlade(x = size.width * 0.38f, y = size.height * 0.22f, radius = 75f, angle = engine.pinwheelAngle)
        drawSawBlade(x = size.width * 0.58f, y = size.height * 0.22f, radius = 75f, angle = -engine.pinwheelAngle)

        // C. DRAW DASHED WHITE TARGET/BOUNCE CIRCULAR GUIDES AROUND PLATFORMS
        engine.platforms.forEach { platform ->
            drawCircle(
                color = Color.White.copy(alpha = 0.6f),
                radius = 80f,
                center = Offset(platform.xBase, platform.yCenter),
                style = Stroke(
                    width = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                )
            )
        }

        // D. DRAW VERTICAL RODS & SLIDING METALLIC DISKS
        engine.platforms.forEach { platform ->
            // 1. Draw the gold/brown vertical slider rod
            drawLine(
                color = Color(0xFF8D6E63),
                start = Offset(platform.currentX, platform.yCenter - platform.yRange - 40f),
                end = Offset(platform.currentX, platform.yCenter + platform.yRange + 40f),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )

            // 2. Draw metallic platform disk
            val platLeft = platform.currentX - platform.width / 2f
            val platTop = platform.currentY - platform.height / 2f

            // Silver metallic gradient
            val diskGradient = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF78909C),
                    Color(0xFFCFD8DC),
                    Color(0xFF455A64),
                    Color(0xFFB0BEC5)
                ),
                start = Offset(platLeft, platTop),
                end = Offset(platLeft + platform.width, platTop + platform.height)
            )

            drawRoundRect(
                brush = diskGradient,
                topLeft = Offset(platLeft, platTop),
                size = Size(platform.width, platform.height),
                cornerRadius = CornerRadius(14f, 14f)
            )

            // Inner dark panel
            drawRoundRect(
                color = Color(0xFF263238),
                topLeft = Offset(platLeft + 6f, platTop + 4f),
                size = Size(platform.width - 12f, platform.height - 8f),
                cornerRadius = CornerRadius(10f, 10f)
            )

            // Neon state indicator lamp: Glows green when visited!
            val indicatorColor = if (platform.isHit) Color(0xFF00E676) else Color(0xFFFF3D00)
            drawCircle(
                color = indicatorColor,
                radius = 6f,
                center = Offset(platform.currentX, platform.currentY)
            )
        }

        // E. DRAW BALL LAUNCHER / CANNON AT THE BOTTOM LEFT (TILTED)
        drawLauncher(engine = engine)

        // F. DRAW BUCKET AT THE MIDDLE RIGHT (CREAM BODY, PINK RIM)
        drawBucket(engine = engine)

        // G. (Trailing colored glow path has been removed per user request)
        engine.activeBalls.forEach { b ->
            // H. DRAW THE BALL (3D Spherical Radial Gradient with matching color)
            val baseColor = b.color
            val lighterColor = Color.White.copy(alpha = 0.6f)
            val darkerColor = baseColor.copy(
                red = baseColor.red * 0.5f,
                green = baseColor.green * 0.5f,
                blue = baseColor.blue * 0.5f
            )
            val ballGradient = Brush.radialGradient(
                colors = listOf(lighterColor, baseColor, darkerColor),
                center = Offset(b.x - b.radius * 0.3f, b.y - b.radius * 0.3f),
                radius = b.radius
            )
            drawCircle(
                brush = ballGradient,
                radius = b.radius,
                center = Offset(b.x, b.y)
            )
            // Shiny highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.5f),
                radius = b.radius * 0.25f,
                center = Offset(b.x - b.radius * 0.4f, b.y - b.radius * 0.4f)
            )
        }

        // I. DRAW AIMING DOTTED TRAJECTORY PARABOLA FROM THE LAUNCHER
        val launcherX = size.width * 0.12f
        val launcherY = size.height * 0.76f
        val angleRad = Math.toRadians(engine.launcherAngle.toDouble())
        val speed = 25.5f + engine.level * 0.2f
        
        var currentX = launcherX
        var currentY = launcherY
        var currentVx = (speed * kotlin.math.cos(angleRad)).toFloat()
        var currentVy = (speed * kotlin.math.sin(angleRad)).toFloat()
        val gravity = 0.55f
        val windX = engine.windX
        
        for (step in 1..40) {
            currentVy += gravity
            currentVx += windX * 0.05f
            currentX += currentVx
            currentY += currentVy
            
            if (step % 2 == 0) {
                drawCircle(
                    color = Color(0xCC00E676),
                    radius = 4f,
                    center = Offset(currentX, currentY)
                )
            }
        }

        // J. DRAW PREVIEW BALL INSIDE THE CANNON
        val previewBallX = (launcherX + cos(angleRad) * 45f).toFloat()
        val previewBallY = (launcherY + sin(angleRad) * 45f).toFloat()
        val previewBaseColor = ballColors[engine.nextColorIndex % ballColors.size]
        val previewDarker = previewBaseColor.copy(
            red = previewBaseColor.red * 0.5f,
            green = previewBaseColor.green * 0.5f,
            blue = previewBaseColor.blue * 0.5f
        )
        val ballRadius = 22f
        val previewGradient = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.6f), previewBaseColor, previewDarker),
            center = Offset(previewBallX - ballRadius * 0.3f, previewBallY - ballRadius * 0.3f),
            radius = ballRadius
        )
        drawCircle(
            brush = previewGradient,
            radius = ballRadius,
            center = Offset(previewBallX, previewBallY)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.5f),
            radius = ballRadius * 0.25f,
            center = Offset(previewBallX - ballRadius * 0.4f, previewBallY - ballRadius * 0.4f)
        )

        // I. DRAW ACTIVE SPARKLE PARTICLES
        engine.particles.forEach { particle ->
            when (particle.type) {
                "heart" -> drawHeartParticle(particle)
                "star" -> drawStarParticle(particle)
                else -> drawCircle(
                    color = particle.color.copy(alpha = particle.life),
                    radius = particle.size * particle.life,
                    center = Offset(particle.x, particle.y)
                )
            }
        }

        // J. DRAW STATIC DECORATIVE BOTTOM-RIGHT FOUR-POINT GOLDEN SPARKLE (MATCHING IMAGE EXACTLY)
        drawSparkleStar4Points(
            center = Offset(size.width * 0.83f, size.height * 0.91f),
            radius = 26f,
            color = Color(0xFFFFE082).copy(alpha = 0.75f)
        )
    }
}

// Draw a pinched 4-point diamond sparkle star
private fun DrawScope.drawSparkleStar4Points(center: Offset, radius: Float, color: Color) {
    val path = Path()
    path.moveTo(center.x, center.y - radius)
    path.quadraticTo(center.x, center.y, center.x + radius, center.y)
    path.quadraticTo(center.x, center.y, center.x, center.y + radius)
    path.quadraticTo(center.x, center.y, center.x - radius, center.y)
    path.quadraticTo(center.x, center.y, center.x, center.y - radius)
    path.close()
    drawPath(path = path, color = color)
}

// Draw a rotating saw-blade gear wheel
private fun DrawScope.drawSawBlade(x: Float, y: Float, radius: Float, angle: Float) {
    val teethCount = 18
    val innerRadius = radius * 0.82f
    val path = Path()

    for (i in 0 until 2 * teethCount) {
        val r = if (i % 2 == 0) radius else innerRadius
        val theta = Math.toRadians(i * (360.0 / (2 * teethCount)) + angle)
        val px = (x + r * cos(theta)).toFloat()
        val py = (y + r * sin(theta)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()

    // Base body gradient matching the metallic teeth
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFB0BEC5), Color(0xFF78909C), Color(0xFF455A64)),
            center = Offset(x, y),
            radius = radius
        )
    )

    // Dark tooth boundary stroke
    drawPath(
        path = path,
        color = Color(0xFF263238),
        style = Stroke(width = 4f)
    )

    // Concentric metallic circles
    drawCircle(
        color = Color(0xFF37474F),
        radius = radius * 0.45f,
        center = Offset(x, y)
    )
    drawCircle(
        color = Color(0xFFCFD8DC),
        radius = radius * 0.22f,
        center = Offset(x, y)
    )
    drawCircle(
        color = Color(0xFF263238),
        radius = radius * 0.08f,
        center = Offset(x, y)
    )
}

// Draw the repeating geometric grid
private fun DrawScope.drawDiamondPattern() {
    val yellowBase = Color(0xFFFDD835) // Richer yellow base matching reference image
    val yellowPattern = Color(0xFFFFEB3B).copy(alpha = 0.45f)
    drawRect(color = yellowBase)

    val diamondSize = 65.dp.toPx()
    val halfDiamond = diamondSize / 2f
    val path = Path()

    val cols = (size.width / diamondSize).toInt() + 2
    val rows = (size.height / halfDiamond).toInt() + 2

    for (i in -1..cols) {
        for (j in -1..rows) {
            val cx = i * diamondSize + (if (j % 2 == 0) halfDiamond else 0f)
            val cy = j * halfDiamond

            path.reset()
            path.moveTo(cx, cy - halfDiamond)
            path.lineTo(cx + halfDiamond, cy)
            path.lineTo(cx, cy + halfDiamond)
            path.lineTo(cx - halfDiamond, cy)
            path.close()

            drawPath(
                path = path,
                color = yellowPattern,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

// Draw cannon launcher with recoil squash/stretch animation (tilted at -62deg on bottom-left)
private fun DrawScope.drawLauncher(engine: ReelsGameEngine) {
    val x = size.width * 0.12f
    val y = size.height * 0.76f
    
    val angleDegrees = engine.launcherAngle + 90f
    
    rotate(degrees = angleDegrees, pivot = Offset(x, y)) {
        val muzzleWidth = 85f
        val muzzleHeight = 125f
        val baseRadius = 55f

        val scaleY = 1.0f - engine.launcherRecoil * 0.35f
        val scaleX = 1.0f + engine.launcherRecoil * 0.25f

        val finalMuzzleHeight = muzzleHeight * scaleY
        val finalMuzzleWidth = muzzleWidth * scaleX
        val finalBaseRadius = baseRadius * scaleX

        // 1. Cannon base body
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF546E7A), Color(0xFF263238))
            ),
            radius = finalBaseRadius,
            center = Offset(x, y)
        )

        // 2. Cannon muzzle tube
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF455A64), Color(0xFF212121), Color(0xFF37474F))
            ),
            topLeft = Offset(x - finalMuzzleWidth / 2f, y - finalMuzzleHeight),
            size = Size(finalMuzzleWidth, finalMuzzleHeight),
            cornerRadius = CornerRadius(14f, 14f)
        )

        // 3. Gold rim lip trim
        drawRoundRect(
            color = Color(0xFFFFA726),
            topLeft = Offset(x - finalMuzzleWidth / 2f - 4f, y - finalMuzzleHeight),
            size = Size(finalMuzzleWidth + 8f, 16f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // 4. Bright green star in center of base
        drawLauncherStar(center = Offset(x, y), radius = 22f * scaleX, color = Color(0xFF00E676))
    }
}

// Draw the star icon on the launcher base
private fun DrawScope.drawLauncherStar(center: Offset, radius: Float, color: Color) {
    val path = Path()
    val points = 5
    val innerRadius = radius / 2.2f
    for (i in 0 until 2 * points) {
        val r = if (i % 2 == 0) radius else innerRadius
        val angle = i * Math.PI / points - Math.PI / 2.0
        val px = (center.x + r * cos(angle)).toFloat()
        val py = (center.y + r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}

// Draw the middle right cup-shaped bucket (cream body with pink rim)
private fun DrawScope.drawBucket(engine: ReelsGameEngine) {
    val x = engine.bucketX
    val y = engine.bucketY
    val w = engine.bucketWidth * 0.75f // Slightly narrower to match cup proportions
    val h = engine.bucketHeight * 0.75f

    val left = x - w / 2f
    val top = y - h / 2f

    // 1. Draw cup body path (trapezoid tapering downwards)
    val cupBodyPath = Path().apply {
        moveTo(left + 8f, top)
        lineTo(left + 18f, top + h)
        lineTo(left + w - 18f, top + h)
        lineTo(left + w - 8f, top)
        close()
    }

    // Fill with soft cream/yellow gradient
    drawPath(
        path = cupBodyPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFDE7), Color(0xFFFFF9C4))
        )
    )

    // Draw vertical stripe details on the cup (as seen in image)
    val stripeCount = 3
    for (i in 1..stripeCount) {
        val fraction = i.toFloat() / (stripeCount + 1)
        val topStripeX = left + 8f + (w - 16f) * fraction
        val bottomStripeX = left + 18f + (w - 36f) * fraction
        drawLine(
            color = Color(0xFFF0F4C3).copy(alpha = 0.5f),
            start = Offset(topStripeX, top),
            end = Offset(bottomStripeX, top + h),
            strokeWidth = 3f
        )
    }

    // Outer thick dark border stroke
    drawPath(
        path = cupBodyPath,
        color = Color(0xFF5D4037),
        style = Stroke(width = 4f)
    )

    // 2. Pink/peach rounded top rim
    val rimHeight = 12f
    drawRoundRect(
        color = Color(0xFFF06292), // Beautiful coral pink rim
        topLeft = Offset(left, top - rimHeight / 2f),
        size = Size(w, rimHeight),
        cornerRadius = CornerRadius(6f, 6f)
    )
    // Rim outline
    drawRoundRect(
        color = Color(0xFF5D4037),
        topLeft = Offset(left, top - rimHeight / 2f),
        size = Size(w, rimHeight),
        style = Stroke(width = 4f),
        cornerRadius = CornerRadius(6f, 6f)
    )
}

private fun DrawScope.drawHeartShape(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y + radius * 0.4f)
        cubicTo(
            center.x - radius * 1.1f, center.y - radius * 0.9f,
            center.x - radius * 1.5f, center.y + radius * 0.3f,
            center.x, center.y + radius * 1.3f
        )
        cubicTo(
            center.x + radius * 1.5f, center.y + radius * 0.3f,
            center.x + radius * 1.1f, center.y - radius * 0.9f,
            center.x, center.y + radius * 0.4f
        )
        close()
    }
    drawPath(path = path, color = color)
}

// Particles rendering
private fun DrawScope.drawHeartParticle(particle: Particle) {
    val size = particle.size * particle.life
    val center = Offset(particle.x, particle.y)
    drawHeartShape(center = center, radius = size, color = particle.color.copy(alpha = particle.life))
}

private fun DrawScope.drawStarParticle(particle: Particle) {
    val r = particle.size * particle.life
    val center = Offset(particle.x, particle.y)
    drawLauncherStar(center = center, radius = r, color = particle.color.copy(alpha = particle.life))
}

// Bold rounded Level indicator text with thick black border
@Composable
fun LevelLabelWithOutline(level: Int) {
    val text = stringResource(id = com.example.R.string.level_label, level)
    Box(contentAlignment = Alignment.Center) {
        // Outline shadow blocks
        val offsets = listOf(
            -2.5f to -2.5f, 2.5f to -2.5f, -2.5f to 2.5f, 2.5f to 2.5f,
            -3f to 0f, 3f to 0f, 0f to -3f, 0f to 3f
        )
        offsets.forEach { (dx, dy) ->
            Text(
                text = text,
                color = Color.Black,
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                fontFamily = VazirmatnFontFamily,
                textAlign = TextAlign.Center,
                modifier = Modifier.offset(dx.dp, dy.dp)
            )
        }

        // Vibrant main overlay text
        Text(
            text = text,
            color = Color.White,
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            fontFamily = VazirmatnFontFamily,
            textAlign = TextAlign.Center
        )
    }
}

// Right aligned green control stack (moved to Left aligned on opposite side): Up arrow, Grid layout (shuffle), Reset
@Composable
fun BoxScope.RightControlsStack(engine: ReelsGameEngine) {
    Column(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .fillMaxHeight(0.4f)
            .padding(end = 12.dp, top = 120.dp)
            .width(60.dp)
            .background(Color.Transparent),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Boost Arrow Up Button (straight arrow pointing up as in image)
        ControlIconButton(
            icon = Icons.Default.ArrowUpward,
            contentDescription = stringResource(id = com.example.R.string.hud_wind_boost),
            onClick = {
                if (engine.activeBalls.isNotEmpty()) {
                    engine.activeBalls = engine.activeBalls.map { b ->
                        b.copy(vy = (b.vy - 5f).coerceAtLeast(-25f))
                    }
                    engine.activeBalls.forEach { b ->
                        engine.spawnSparkles(b.x, b.y, Color.Cyan, count = 12, type = "spark")
                    }
                    GameSoundPlayer.playTone(660f, 100, "triangle")
                } else {
                    engine.fireBall()
                }
            }
        )

        // 2. Apps/Grid / Platform Shuffler Button (grid of dots matching image)
        ControlIconButton(
            icon = Icons.Default.Apps,
            contentDescription = stringResource(id = com.example.R.string.hud_shuffle),
            onClick = {
                engine.platforms.forEach { p ->
                    p.timeX = Random.nextFloat() * 15f
                    p.timeY = Random.nextFloat() * 15f
                    p.speedX = 0.5f + Random.nextFloat() * 2.2f
                    p.speedY = 0.6f + Random.nextFloat() * 2.5f
                }
                GameSoundPlayer.playTone(400f, 150, "square")
                engine.spawnSparkles(engine.screenWidth / 2f, engine.screenHeight * 0.5f, Color(0xFFFFD700), count = 15)
            }
        )

        // 3. Reset Button (circular reload arrow)
        ControlIconButton(
            icon = Icons.Default.Refresh,
            contentDescription = stringResource(id = com.example.R.string.hud_reset),
            onClick = {
                engine.restartCurrentLevel()
                GameSoundPlayer.playTone(300f, 180, "sine")
            }
        )
    }
}

@Composable
fun ControlIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(54.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(Color(0xFF81C784)) // Light green background matching reference image
            .border(
                width = 3.dp,
                color = Color(0xFF2E7D32), // Dark green outline border
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            )
            .testTag("control_btn_$contentDescription"),
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color(0xFF1B5E20))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(30.dp)
        )
    }
}

// Instagram Reels style sidebar metrics
@Composable
fun ReelsRightSidebar(engine: ReelsGameEngine) {
    // No-op - removed Reels metrics HUD to keep only essential gameplay HUD
}

@Composable
fun BucketScoreBadge(score: Int) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.85f)),
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.ShoppingBag,
                contentDescription = "Bucket Score",
                tint = Color(0xFFFF4081),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = String.format("%,d", score),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ReelsSidebarMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    label: String,
    scale: Float = 1.0f,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            )
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .testTag("reels_sidebar_metric_$label")
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(26.dp)
            )
        }
        if (label.isNotEmpty()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = LocalTextStyle.current.copy(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.8f),
                        offset = Offset(1f, 1f),
                        blurRadius = 3f
                    )
                )
            )
        }
    }
}

// Bottom Reels user caption details
@Composable
fun BottomProfileOverlay(engine: ReelsGameEngine, modifier: Modifier = Modifier) {
    // No-op - removed Reels caption details to keep UI streamlined and clean
}

// Custom interactive comments sheet modal
@Composable
fun CommentsBottomSheet(
    commentsCount: Int,
    onClose: () -> Unit,
    onAddComment: () -> Unit
) {
    // No-op - comments sheet not needed for pure gameplay experience
}

// Gorgeous Level Won modal dialog with score card statistics
@Composable
fun LevelWonOverlay(
    level: Int,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            modifier = Modifier
                .width(320.dp)
                .padding(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Triumphant level trophy/medal drawing
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFFEB3B), Color(0xFFF57F17))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Trophy",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = stringResource(id = com.example.R.string.level_won_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E676),
                    textAlign = TextAlign.Center,
                    fontFamily = VazirmatnFontFamily
                )

                Text(
                    text = stringResource(id = com.example.R.string.level_won_desc, level),
                    fontSize = 14.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    fontFamily = VazirmatnFontFamily
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onReplay,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("replay_level_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.White)
                    ) {
                        Text(
                            text = stringResource(id = com.example.R.string.level_won_replay),
                            fontWeight = FontWeight.Bold,
                            fontFamily = VazirmatnFontFamily
                        )
                    }

                    Button(
                        onClick = onNextLevel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("next_level_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                    ) {
                        Text(
                            text = stringResource(id = com.example.R.string.level_won_next),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontFamily = VazirmatnFontFamily
                        )
                    }
                }
            }
        }
    }
}

// Utility formatting for metric labels (e.g. 14200 -> 14.2K)
private fun formatCount(count: Int): String {
    return if (count >= 1000) {
        String.format("%.1fK", count / 1000f)
    } else {
        count.toString()
    }
}

@Composable
fun LoaderScreen(engine: ReelsGameEngine, onLoadingComplete: () -> Unit) {
    var progress by remember { mutableStateOf(0f) }
    
    val initStr = stringResource(id = com.example.R.string.loader_initializing)
    val physicsStr = stringResource(id = com.example.R.string.loader_loading_physics)
    val calibratingStr = stringResource(id = com.example.R.string.loader_calibrating)
    val targetsStr = stringResource(id = com.example.R.string.loader_setting_targets)
    val audioStr = stringResource(id = com.example.R.string.loader_setting_audio)
    val readyStr = stringResource(id = com.example.R.string.loader_ready)
    
    var statusText by remember { mutableStateOf(initStr) }

    LaunchedEffect(Unit) {
        val statuses = listOf(
            initStr,
            physicsStr,
            calibratingStr,
            targetsStr,
            audioStr,
            readyStr
        )
        val duration = 2200f
        val steps = 50
        for (i in 1..steps) {
            delay((duration / steps).toLong())
            progress = i / steps.toFloat()
            statusText = statuses[((i - 1) * statuses.size / steps).coerceAtMost(statuses.size - 1)]
        }
        delay(300)
        onLoadingComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedBackground()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            var rotationAngle by remember { mutableStateOf(0f) }
            LaunchedEffect(Unit) {
                while (true) {
                    withFrameMillis {
                        rotationAngle = (rotationAngle + 2f) % 360f
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(120.dp)
                    .border(3.dp, Color(0xFFFFD500), CircleShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Casino,
                    contentDescription = "Gears",
                    tint = Color(0xFFFFD500),
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer(rotationZ = rotationAngle)
                )
            }

            Text(
                text = stringResource(id = com.example.R.string.game_title),
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFFD600),
                textAlign = TextAlign.Center,
                fontFamily = VazirmatnFontFamily
            )

            Text(
                text = stringResource(id = com.example.R.string.game_subtitle),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E676),
                textAlign = TextAlign.Center,
                fontFamily = VazirmatnFontFamily
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(7.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF00E676), Color(0xFF00B0FF))
                            )
                        )
                )
            }

            Text(
                text = "${(progress * 100).toInt()}%",
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center,
                fontFamily = VazirmatnFontFamily
            )

            Text(
                text = statusText,
                fontSize = 14.sp,
                color = Color.LightGray.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                fontFamily = VazirmatnFontFamily
            )
        }
    }
}

@Composable
fun AnimatedBackground() {
    val infiniteTransition = rememberInfiniteTransition(label = "bg_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // Premium deep dark blue gradient
        val brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0F1A24),
                Color(0xFF142230),
                Color(0xFF1B2E40)
            )
        )
        drawRect(brush = brush)

        // Floating ambient light pulses
        val pulseY1 = height * 0.25f + sin(phase) * 60f
        val pulseX1 = width * 0.3f + cos(phase) * 40f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF00E676).copy(alpha = 0.08f), Color.Transparent),
                center = Offset(pulseX1, pulseY1),
                radius = 350f
            ),
            radius = 350f,
            center = Offset(pulseX1, pulseY1)
        )

        val pulseY2 = height * 0.75f - sin(phase * 1.2f) * 80f
        val pulseX2 = width * 0.7f - cos(phase * 0.8f) * 50f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF00B0FF).copy(alpha = 0.08f), Color.Transparent),
                center = Offset(pulseX2, pulseY2),
                radius = 400f
            ),
            radius = 400f,
            center = Offset(pulseX2, pulseY2)
        )
    }
}

@Composable
fun GlowStartButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Button(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(60.dp)
                .testTag("play_game_btn"),
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF00E676),
                contentColor = Color.Black
            ),
            border = BorderStroke(3.dp, Color(0xFF004D40))
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = Color.Black
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "شروع بازی پرش",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                fontFamily = VazirmatnFontFamily
            )
        }
    }
}

@Composable
fun MenuScreen(
    engine: ReelsGameEngine,
    unlockedLevel: Int,
    bestScores: Map<Int, Int>,
    onUnlockedLevelChanged: (Int) -> Unit,
    onBestScoresChanged: (Map<Int, Int>) -> Unit,
    onStartGame: () -> Unit
) {
    var selectedLevel by remember { mutableStateOf(engine.level) }
    var showGuide by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("BounceGamePrefs", Context.MODE_PRIVATE) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedBackground()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = stringResource(id = com.example.R.string.game_title),
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFFD600),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp),
                fontFamily = VazirmatnFontFamily
            )

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2E3E).copy(alpha = 0.9f)),
                border = BorderStroke(2.dp, Color(0xFF00B0FF)),
                modifier = Modifier.fillMaxWidth(0.95f),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(id = com.example.R.string.menu_choose_level),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        fontFamily = VazirmatnFontFamily
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (row in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                for (col in 1..5) {
                                    val lvl = row * 5 + col
                                    val isSelected = selectedLevel == lvl
                                    val isLocked = lvl > unlockedLevel
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isLocked) {
                                                    Brush.radialGradient(
                                                        colors = listOf(Color(0xFF37474F), Color(0xFF263238))
                                                    )
                                                } else if (isSelected) {
                                                    Brush.radialGradient(
                                                        colors = listOf(Color(0xFF00E676), Color(0xFF004D40))
                                                    )
                                                } else {
                                                    Brush.radialGradient(
                                                        colors = listOf(Color(0xFF546E7A), Color(0xFF37474F))
                                                    )
                                                }
                                            )
                                            .border(
                                                width = 2.dp,
                                                color = if (isSelected) Color.White else Color.Gray.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                            .clickable(enabled = !isLocked) {
                                                selectedLevel = lvl
                                                engine.level = lvl
                                                engine.resetLevel()
                                                GameSoundPlayer.playTone(523.25f + lvl * 30f, 100, "sine")
                                            }
                                            .testTag("level_select_$lvl"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isLocked) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Locked",
                                                tint = Color.White.copy(alpha = 0.4f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "$lvl",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                fontFamily = VazirmatnFontFamily
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val challengeDesc = when (selectedLevel) {
                        1 -> "🎯 دو پله ملایم: مراحل اولیه با سکوهای فوق‌العاده عریض برای یادگیری راحت بازی."
                        2 -> "🪜 آبشار زیگزاگی: سه سکوی عریض با چیدمان چپ و راست برای پرش‌های جذاب مارپیچ."
                        3 -> "↔️ رقص افقی: سه سکوی مواج با حرکت افقی نرم در جهت‌های مخالف."
                        4 -> "🌀 آسانسور آسمانی: سکوهایی با جابجایی عمودی گسترده شبیه آسانسورهای تندرو."
                        5 -> "⚙️ پروانه‌های دورانی: اولین برخورد با سکوهای چرخشی چالش‌برانگیز."
                        6 -> "🌬️ دالان بادگیر: پرتاب شلیک‌ها با نیروی مداوم باد جانبی."
                        7 -> "👻 پل‌های ارواح: سکوهای جادویی که به صورت دوره‌ای ناپدید و آشکار می‌شوند."
                        8 -> "🪐 مدار نگهبان: سکوهای متحرک دایره‌ای شکل که پیوسته در حال گردش هستند."
                        9 -> "🥅 سبد نوسانی: هدف نهایی بازی هم شروع به حرکت افقی می‌کند!"
                        10 -> "⛔ منطقه ممنوعه: سکوی قرمز رنگ مرگبار که شلیک‌های شما را جریمه می‌کند."
                        11 -> "🌪️ طوفان مارپیچ: ترکیب سخت از سکوهای مداری و باد مخالف سهمگین."
                        12 -> "🎭 سراب دوگانه: دو پلتفرم مجزا به صورت تناوبی محو می‌شوند."
                        13 -> "⚙️ ارگ مکانیکی: سکوهای چرخنده، سبد متحرک و مین قرمز در یکجا!"
                        14 -> "🌪️ گردباد وحشی: طوفان بسیار قدرتمند به همراه چرخش سکوهای معلق."
                        15 -> "🏆 قهرمان نهایی پرش: چالش نهایی شامل تمام مکانیک‌های چرخشی، محو شونده و ممنوعه!"
                        else -> "🔥 چالش نهایی رویه‌ای: مراحل نامحدود با فیزیک تصادفی و تایید شده!"
                    }

                    Text(
                        text = challengeDesc,
                        fontSize = 13.sp,
                        color = Color(0xFFCFD8DC),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        fontFamily = VazirmatnFontFamily
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2A32).copy(alpha = 0.95f)),
                border = BorderStroke(1.5.dp, Color(0xFFFFD600).copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth(0.95f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(id = com.example.R.string.menu_max_progress),
                            fontSize = 12.sp,
                            color = Color.LightGray,
                            fontFamily = VazirmatnFontFamily
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(id = com.example.R.string.level_label, unlockedLevel),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD600),
                            fontFamily = VazirmatnFontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(40.dp)
                            .background(Color.Gray.copy(alpha = 0.3f))
                    )

                    val bestScore = bestScores[selectedLevel] ?: 0
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(id = com.example.R.string.menu_best_record, selectedLevel),
                            fontSize = 12.sp,
                            color = Color.LightGray,
                            fontFamily = VazirmatnFontFamily
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (bestScore == 0) stringResource(id = com.example.R.string.menu_no_record) else stringResource(id = com.example.R.string.menu_shots_count, bestScore),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E676),
                            fontFamily = VazirmatnFontFamily
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(0.85f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { showGuide = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF00B0FF)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFF00B0FF)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.HelpOutline,
                        contentDescription = stringResource(id = com.example.R.string.menu_guide),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = com.example.R.string.menu_guide),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = VazirmatnFontFamily
                    )
                }

                OutlinedButton(
                    onClick = {
                        sharedPrefs.edit().clear().apply()
                        onUnlockedLevelChanged(1)
                        onBestScoresChanged((1..15).associateWith { 0 })
                        selectedLevel = 1
                        engine.level = 1
                        engine.resetLevel()
                        GameSoundPlayer.playTone(200f, 300, "square")
                    },
                    modifier = Modifier
                        .weight(0.8f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.Red.copy(alpha = 0.8f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(id = com.example.R.string.menu_reset_progress),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = com.example.R.string.menu_reset_progress),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = VazirmatnFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            GlowStartButton(
                onClick = {
                    engine.level = selectedLevel
                    engine.resetLevel()
                    onStartGame()
                    GameSoundPlayer.playTone(880f, 200, "sine")
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showGuide) {
        AlertDialog(
            onDismissRequest = { showGuide = false },
            confirmButton = {
                Button(
                    onClick = { showGuide = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Text(
                        text = stringResource(id = com.example.R.string.guide_understand),
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontFamily = VazirmatnFontFamily
                    )
                }
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Help,
                        contentDescription = null,
                        tint = Color(0xFFFFD600),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = stringResource(id = com.example.R.string.guide_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        fontFamily = VazirmatnFontFamily
                    )
                }
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        GuideItem(
                            icon = Icons.Default.AdsClick,
                            iconColor = Color(0xFF00B0FF),
                            title = stringResource(id = com.example.R.string.guide_aim_shoot_title),
                            description = stringResource(id = com.example.R.string.guide_aim_shoot_desc)
                        )
                    }
                    item {
                        GuideItem(
                            icon = Icons.Default.RadioButtonChecked,
                            iconColor = Color(0xFFFFD600),
                            title = stringResource(id = com.example.R.string.guide_platforms_title),
                            description = stringResource(id = com.example.R.string.guide_platforms_desc)
                        )
                    }
                    item {
                        GuideItem(
                            icon = Icons.Default.ShoppingBag,
                            iconColor = Color(0xFFE040FB),
                            title = stringResource(id = com.example.R.string.guide_basket_title),
                            description = stringResource(id = com.example.R.string.guide_basket_desc)
                        )
                    }
                    item {
                        GuideItem(
                            icon = Icons.Default.Cyclone,
                            iconColor = Color(0xFFEF5350),
                            title = stringResource(id = com.example.R.string.guide_obstacles_title),
                            description = stringResource(id = com.example.R.string.guide_obstacles_desc)
                        )
                    }
                }
            },
            containerColor = Color(0xFF1E2E3E),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
fun GuideItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    description: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(iconColor.copy(alpha = 0.15f), CircleShape)
                .border(1.dp, iconColor.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontFamily = VazirmatnFontFamily
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                fontSize = 13.sp,
                color = Color.LightGray,
                lineHeight = 18.sp,
                fontFamily = VazirmatnFontFamily
            )
        }
    }
}

@Composable
fun GameOverOverlay(
    onRetry: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .clickable(enabled = true, onClick = {}), // consume touch events
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            modifier = Modifier
                .width(320.dp)
                .padding(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFEF5350), Color(0xFFB71C1C))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SentimentVeryDissatisfied,
                        contentDescription = "Game Over",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = "بازی تمام شد!",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFEF5350),
                    textAlign = TextAlign.Center,
                    fontFamily = VazirmatnFontFamily
                )

                Text(
                    text = "تمام شلیک‌ها تمام شدند اما امتیاز به صفر نرسید. دوباره شانس خود را امتحان کنید!",
                    fontSize = 14.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    fontFamily = VazirmatnFontFamily
                )

                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("retry_game_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                ) {
                    Text(
                        text = "دوباره بازی کن",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontFamily = VazirmatnFontFamily
                    )
                }

                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exit_game_btn"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "خروج به منو",
                        fontWeight = FontWeight.Bold,
                        fontFamily = VazirmatnFontFamily
                    )
                }
            }
        }
    }
}

@Composable
fun PauseMenuOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .clickable(enabled = true, onClick = {}), // consume touch events
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2A32)),
            modifier = Modifier
                .width(320.dp)
                .padding(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF00B0FF), Color(0xFF01579B))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Paused",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = "بازی متوقف شد",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00B0FF),
                    textAlign = TextAlign.Center,
                    fontFamily = VazirmatnFontFamily
                )

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resume_game_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF))
                ) {
                    Text(
                        text = "ادامه بازی",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontFamily = VazirmatnFontFamily
                    )
                }

                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restart_level_btn"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "شروع مجدد مرحله",
                        fontWeight = FontWeight.Bold,
                        fontFamily = VazirmatnFontFamily
                    )
                }

                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exit_to_menu_btn"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "خروج به منو",
                        fontWeight = FontWeight.Bold,
                        fontFamily = VazirmatnFontFamily
                    )
                }
            }
        }
    }
}
