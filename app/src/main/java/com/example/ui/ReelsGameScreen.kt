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
            when (engine.currentScreen) {
                ScreenState.LOADER -> {
                    LoaderScreen(engine = engine, onLoadingComplete = {
                        engine.currentScreen = ScreenState.MENU
                    })
                }
                ScreenState.MENU -> {
                    MenuScreen(engine = engine, onStartGame = {
                        engine.currentScreen = ScreenState.PLAYING
                    })
                }
                ScreenState.PLAYING -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                // Tap interaction: click directly on the shooter to fire!
                                // Shooter is located at x = screenWidth * 0.12f, y = screenHeight * 0.76f
                                detectTapGestures { offset ->
                                    val launcherX = engine.screenWidth * 0.12f
                                    val launcherY = engine.screenHeight * 0.76f
                                    val dx = offset.x - launcherX
                                    val dy = offset.y - launcherY
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                    
                                    if (dist < 150f) { // Touch target radius for the launcher: 150px
                                        engine.fireBall()
                                    } else {
                                        // Tap elsewhere aims, but does not shoot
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
                                    fontWeight = FontWeight.Black,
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

                        // 3. BACK TO MENU BUTTON (TOP LEFT CORNER)
                        IconButton(
                            onClick = {
                                engine.currentScreen = ScreenState.MENU
                                GameSoundPlayer.playTone(440f, 150, "sine")
                            },
                            modifier = Modifier
                                .padding(16.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF5350)) // Elegant red back-to-menu button
                                .border(2.dp, Color(0xFFC62828), CircleShape)
                                .align(Alignment.TopStart)
                                .testTag("back_to_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Main Menu",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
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

        // I. DRAW AIMING DOTTED LINE FROM THE LAUNCHER
        val launcherX = size.width * 0.12f
        val launcherY = size.height * 0.76f
        val angleRad = Math.toRadians(engine.launcherAngle.toDouble())
        val targetX = (launcherX + cos(angleRad) * 200f).toFloat()
        val targetY = (launcherY + sin(angleRad) * 200f).toFloat()
        drawLine(
            color = Color(0x9900E676),
            start = Offset(launcherX, launcherY),
            end = Offset(targetX, targetY),
            strokeWidth = 6f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
        )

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
    val text = "LEVEL $level"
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
                fontFamily = FontFamily.SansSerif,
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
            fontFamily = FontFamily.SansSerif,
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
            contentDescription = "Wind Boost",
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
            contentDescription = "Shuffle platforms",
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
            contentDescription = "Reset level",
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
    Column(
        modifier = Modifier
            .fillMaxHeight(0.55f)
            .width(72.dp)
            .padding(end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))

        // Bucket score countdown display badge
        BucketScoreBadge(score = engine.score)

        // Reels Like heart button (animated & interactive!)
        var likedByUser by remember { mutableStateOf(false) }
        var likeScale by remember { mutableStateOf(1f) }
        val likeAnim = animateFloatAsState(
            targetValue = likeScale,
            animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium)
        )
        ReelsSidebarMetric(
            icon = if (likedByUser) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            color = if (likedByUser) Color(0xFFFF2F6D) else Color.White,
            label = formatCount(engine.likes),
            scale = likeAnim.value,
            onClick = {
                likedByUser = !likedByUser
                if (likedByUser) {
                    engine.likes++
                    likeScale = 1.4f
                    GameSoundPlayer.playTone(587f, 90, "sine")
                    engine.spawnSparkles(engine.screenWidth * 0.8f, engine.screenHeight * 0.45f, Color(0xFFFF2F6D), count = 10, type = "heart")
                } else {
                    engine.likes--
                    likeScale = 1f
                }
            }
        )
        LaunchedEffect(likeScale) {
            if (likeScale > 1f) {
                delay(120)
                likeScale = 1f
            }
        }

        // Comments bubble button
        ReelsSidebarMetric(
            icon = Icons.Outlined.ModeComment,
            color = Color.White,
            label = formatCount(engine.comments),
            onClick = {
                engine.showCommentsSheet = true
                GameSoundPlayer.playTone(480f, 70, "sine")
            }
        )

        // Share button
        ReelsSidebarMetric(
            icon = Icons.Outlined.Share,
            color = Color.White,
            label = formatCount(engine.shares),
            onClick = {
                engine.shares++
                GameSoundPlayer.playTone(520f, 80, "sine")
                engine.spawnSparkles(engine.screenWidth / 2f, engine.screenHeight / 2f, Color.White, count = 20)
            }
        )

        // Bookmark button
        var savedByUser by remember { mutableStateOf(false) }
        ReelsSidebarMetric(
            icon = if (savedByUser) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            color = if (savedByUser) Color(0xFFFFD700) else Color.White,
            label = formatCount(engine.saves),
            onClick = {
                savedByUser = !savedByUser
                if (savedByUser) {
                    engine.saves++
                    GameSoundPlayer.playTone(620f, 100, "triangle")
                } else {
                    engine.saves--
                }
            }
        )

        // Audio mute toggle button
        var isAudioMuted by remember { mutableStateOf(false) }
        ReelsSidebarMetric(
            icon = if (isAudioMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
            color = Color.White,
            label = if (isAudioMuted) "Mute" else "Sound",
            onClick = {
                isAudioMuted = !isAudioMuted
                GameSoundPlayer.toggleMute()
            }
        )

        // Three dots Options
        ReelsSidebarMetric(
            icon = Icons.Default.MoreHoriz,
            color = Color.White,
            label = "",
            onClick = {
                GameSoundPlayer.playTone(400f, 60, "sine")
            }
        )
    }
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
    var expandedDescription by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .padding(start = 16.dp, end = 80.dp, bottom = 28.dp)
            .background(Color.Transparent),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Profile user and Follow button row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Gradient user avatar circle with custom graphics
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFFF4081), Color(0xFFFFEB3B), Color(0xFF00E676))
                        )
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF263238)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "RG",
                    color = Color(0xFF00E676),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            // Username
            Text(
                text = "@ReelsGamer_Pro",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                style = LocalTextStyle.current.copy(
                    shadow = Shadow(Color.Black, Offset(1f, 1f), 3f)
                )
            )

            // Follow button pill
            Button(
                onClick = {
                    engine.isFollowing = !engine.isFollowing
                    GameSoundPlayer.playTone(660f, 100, "sine")
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (engine.isFollowing) Color.Gray.copy(alpha = 0.6f) else Color(0xFF00E676),
                    contentColor = Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(28.dp)
                    .testTag("follow_button")
            ) {
                Text(
                    text = if (engine.isFollowing) "Following" else "Follow",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Mini game captions & expandable text description
        val fullCaption = "Can you beat Level ${engine.level}? 🎯 Match the oscillating slider disks in sequence to shoot the red ball directly into the heart collection bucket! 🔄 Shuffle platforms dynamically if you get stuck. #reels #satisfying #minigame #physics #bounce"

        Column {
            Text(
                text = if (expandedDescription) fullCaption else fullCaption.take(75) + "...",
                color = Color.White,
                fontSize = 13.sp,
                style = LocalTextStyle.current.copy(
                    shadow = Shadow(Color.Black, Offset(1f, 1f), 3f)
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (expandedDescription) "See less" else "See more",
                color = Color(0xFFB0BEC5),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { expandedDescription = !expandedDescription }
                    .testTag("expand_caption_btn")
            )
        }
    }
}

// Custom interactive comments sheet modal
@Composable
fun CommentsBottomSheet(
    commentsCount: Int,
    onClose: () -> Unit,
    onAddComment: () -> Unit
) {
    var newCommentText by remember { mutableStateOf("") }
    val sampleComments = remember {
        mutableStateListOf(
            "This is so satisfying to watch! 😍" to "user_aesthetic",
            "Level 3 was so hard, final timing is crazy! 😭" to "bounce_master",
            "Insane physics on the last platform jump! 🔥" to "phys_coder",
            "I love the pinwheels rotating, nice touch" to "vintage_vibes"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onClose() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .clickable(enabled = false) {}, // prevent click-through closes
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Comments sheet header title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comments ($commentsCount)",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onClose) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Divider(color = Color.Gray.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 8.dp))

                // Scrollable messages list
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(sampleComments) { comment ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF37474F)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = comment.second.take(2).uppercase(),
                                    color = Color(0xFF00E676),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = "@" + comment.second,
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = comment.first,
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                Divider(color = Color.Gray.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 8.dp))

                // Type/Add custom user comments bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCommentText,
                        onValueChange = { newCommentText = it },
                        placeholder = { Text("Add comment...", color = Color.Gray) },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color(0xFF00E676),
                            unfocusedIndicatorColor = Color.Gray
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_input_field")
                    )

                    Button(
                        onClick = {
                            if (newCommentText.isNotBlank()) {
                                sampleComments.add(newCommentText to "you")
                                newCommentText = ""
                                onAddComment()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676)),
                        modifier = Modifier.testTag("comment_submit_btn")
                    ) {
                        Text("Post", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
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
                    text = "LEVEL COMPLETE!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E676),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Awesome performance! You have cleared Level $level with precision timing.",
                    fontSize = 14.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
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
                        Text("Replay", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onNextLevel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("next_level_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                    ) {
                        Text("Next Level", color = Color.Black, fontWeight = FontWeight.Bold)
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
    var statusText by remember { mutableStateOf("Initializing Game Engine...") }

    LaunchedEffect(Unit) {
        val statuses = listOf(
            "Initializing Game Engine...",
            "Loading High-Fidelity Physics...",
            "Calibrating Pinwheel Gears...",
            "Setting Up Target Nodes...",
            "Buffering Audio Buffers...",
            "Ready to Roll!"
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
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = 100.dp)
                    .background(Color(0xFFFFD700).copy(alpha = 0.05f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .align(Alignment.BottomCenter)
                    .offset(y = (-100).dp)
                    .background(Color(0xFF00E676).copy(alpha = 0.05f), CircleShape)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            var rotationAngle by remember { mutableStateOf(0f) }
            LaunchedEffect(Unit) {
                while (true) {
                    withFrameMillis {
                        rotationAngle = (rotationAngle + 1.5f) % 360f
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
                text = "REELS CANNON",
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )

            Text(
                text = "BOUNCE & SCORE",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E676),
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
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
                textAlign = TextAlign.Center
            )

            Text(
                text = statusText,
                fontSize = 13.sp,
                color = Color.LightGray.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MenuScreen(engine: ReelsGameEngine, onStartGame: () -> Unit) {
    var selectedLevel by remember { mutableStateOf(engine.level) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF141E30), Color(0xFF243B55))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = "REELS CANNON",
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFFD600),
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2E3E).copy(alpha = 0.9f)),
                border = BorderStroke(2.dp, Color(0xFF00B0FF)),
                modifier = Modifier.fillMaxWidth(0.95f),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "CHOOSE LEVEL",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 2.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        (1..6).forEach { lvl ->
                            val isSelected = selectedLevel == lvl
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            Brush.radialGradient(
                                                colors = listOf(Color(0xFF00E676), Color(0xFF004D40))
                                            )
                                        } else {
                                            Brush.radialGradient(
                                                colors = listOf(Color(0xFF37474F), Color(0xFF212121))
                                            )
                                        }
                                    )
                                    .border(
                                        width = 2.dp,
                                        color = if (isSelected) Color.White else Color.Gray.copy(alpha = 0.5f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedLevel = lvl
                                        engine.level = lvl
                                        engine.resetLevel()
                                        GameSoundPlayer.playTone(523.25f + lvl * 50f, 100, "sine")
                                    }
                                    .testTag("level_select_$lvl"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$lvl",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    val challengeDesc = when (selectedLevel) {
                        1 -> "🎯 دو پله ملایم: مراحل اولیه با سکوهای فوق‌العاده عریض برای یادگیری راحت بازی."
                        2 -> "🪜 آبشار زیگزاگی: سه سکوی عریض با چیدمان چپ و راست برای پرش‌های جذاب مارپیچ."
                        3 -> "↔️ رقص افقی: سه سکوی مواج با حرکت افقی نرم در جهت‌های مخالف."
                        4 -> "🌀 آسانسور آسمانی: سکوهایی با جابجایی عمودی گسترده شبیه آسانسورهای تندرو."
                        5 -> "🪜 تار عنکبوت ضربدری: ۴ سکوی عریض و پویا با ترکیب حرکت‌های عمودی و افقی."
                        6 -> "👹 مدار فضایی: چالش نهایی مایکرو با حرکت‌های دایره‌ای و مایل سریع!"
                        else -> "🔥 چالش نهایی کیهانی: برای پیروزی امتیاز را به صفر برسانید!"
                    }

                    Text(
                        text = challengeDesc,
                        fontSize = 13.sp,
                        color = Color(0xFFCFD8DC),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth(0.95f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "🎮 HOW TO PLAY",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFD600)
                    )
                    Text(
                        text = "• 👆 Drag your finger on the screen to AIM the Cannon.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                    Text(
                        text = "• 💥 Click directly on the CANNON to FIRE the ball.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                    Text(
                        text = "• 🔄 Hit ALL platform indicators in sequence to unlock the bucket.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                    Text(
                        text = "• 🪣 Get sequenced balls in the bucket to count down the score from 40 to 0!",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    engine.level = selectedLevel
                    engine.resetLevel()
                    onStartGame()
                    GameSoundPlayer.playTone(880f, 200, "sine")
                },
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(56.dp)
                    .testTag("play_game_btn"),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00E676),
                    contentColor = Color.Black
                ),
                border = BorderStroke(3.dp, Color(0xFF004D40))
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play",
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PLAY NOW",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
