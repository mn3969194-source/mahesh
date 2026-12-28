package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.AXE_DEFS
import com.example.game.HOTBAR_ITEMS
import com.example.game.HotbarItem
import com.example.game.parseColorHex
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenDark
import com.example.ui.theme.AccentGreenEnd
import com.example.ui.theme.AccentGreenStart
import com.example.ui.theme.CityAmberEnd
import com.example.ui.theme.CityAmberStart
import com.example.ui.theme.CityAmberText
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.DiamondCyanLight
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.PanelButton
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.ToastBg
import com.example.ui.theme.ToastBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun SplashOverlay(
    logoBitmaps: List<ImageBitmap>,
    onSkip: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "splash_hop")
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(2100, easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2C5A8A), Color(0xFF0B1228)),
                    radius = 1200f
                )
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onSkip()
                }
            }
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                logoBitmaps.forEachIndexed { idx, bmp ->
                    val offsetY by infinite.animateFloat(
                        initialValue = 0f,
                        targetValue = -16f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(550, delayMillis = idx * 140, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "cube_$idx"
                    )
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .offset(y = offsetY.dp)
                            .size(56.dp)
                            .border(2.dp, Color(0x88000000), RoundedCornerShape(4.dp))
                    )
                }
            }

            Text(
                text = stringResource(R.string.brand_title),
                color = AccentGreen,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp
            )

            Text(
                text = stringResource(R.string.splash_subtitle),
                color = Color(0xFFC8D6EE),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.5.sp
            )

            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .width(240.dp)
                    .height(10.dp)
                    .border(2.dp, Color(0x66FFFFFF), RoundedCornerShape(2.dp))
                    .background(Color(0x66000000))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value)
                        .background(AccentGreen)
                )
            }

            Text(
                text = stringResource(R.string.splash_skip),
                color = Color(0xFF8FA3C4),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun CrosshairReticle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawLine(Color(0x99000000), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 5f)
        drawLine(Color(0x99000000), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 5f)
        drawLine(Color(0xEEFFFFFF), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2.5f)
        drawLine(Color(0xEEFFFFFF), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2.5f)
    }
}

@Composable
fun GameHudOverlay(
    state: GameUiState,
    blockIcons: Map<Byte, ImageBitmap>,
    axeIcons: Map<String, ImageBitmap>,
    onSelectSlot: (Int) -> Unit,
    onTeleportCity: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenRate: () -> Unit,
    onToggleNight: () -> Unit,
    onToggleFly: () -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onNewWorld: () -> Unit,
    onLookDelta: (Float, Float) -> Unit,
    onStickChanged: (Float, Float) -> Unit,
    onJumpHeld: (Boolean) -> Unit,
    onBreak: () -> Unit,
    onPlace: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 620.dp

        // Full-screen drag-to-look touch surface (right side & center behind HUD)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.activeModal, state.showSplash) {
                    if (state.activeModal != ActiveModal.NONE || state.showSplash) return@pointerInput
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onLookDelta(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // Top Navigation Bar
        TopGameBar(
            state = state,
            isWide = isWide,
            onOpenPlayer = onOpenPlayer,
            onTeleportCity = onTeleportCity,
            onOpenInvite = onOpenInvite,
            onToggleNight = onToggleNight,
            onSave = onSave,
            onLoad = onLoad,
            onNewWorld = onNewWorld,
            onOpenMenu = onOpenMenu,
            onOpenRate = onOpenRate,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC000000), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )

        // Toast Banner
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 62.dp, start = 16.dp, end = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(ToastBg, RoundedCornerShape(12.dp))
                    .border(1.dp, ToastBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = state.toastMessage.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Crosshair centered in viewport
        CrosshairReticle(modifier = Modifier.align(Alignment.Center))

        // Virtual Joystick (Bottom Left above hotbar)
        VirtualJoystick(
            onStickChanged = onStickChanged,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 18.dp, bottom = 106.dp)
        )

        // Right Action Buttons (Jump, Break/Axe, Place, Fly)
        ActionControlsCluster(
            flyMode = state.flyMode,
            onJumpHeld = onJumpHeld,
            onBreak = onBreak,
            onPlace = onPlace,
            onToggleFly = onToggleFly,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 106.dp)
        )

        // Bottom Crystal Counter + Dual Hotbar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 8.dp, start = 8.dp, end = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CrystalCounterPill(
                found = state.crystalsFound,
                total = state.crystalsTotal,
                popToken = state.crystalPopToken
            )

            SelectedItemChip(selectedSlot = state.selectedSlot)

            HotbarStrip(
                selectedSlot = state.selectedSlot,
                blockIcons = blockIcons,
                axeIcons = axeIcons,
                onSelectSlot = onSelectSlot
            )
        }
    }
}

@Composable
private fun TopGameBar(
    state: GameUiState,
    isWide: Boolean,
    onOpenPlayer: () -> Unit,
    onTeleportCity: () -> Unit,
    onOpenInvite: () -> Unit,
    onToggleNight: () -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onNewWorld: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenRate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = remember(state.profile.shirt) {
        Color(parseColorHex(state.profile.shirt, 0xFF3F7FD6.toInt()))
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Brand label
        Text(
            text = stringResource(R.string.brand_title),
            color = AccentGreen,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.4.sp,
            maxLines = 1
        )

        // Player HUD Pill
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xCC1B1E2B))
                .border(1.dp, Color(0xFF4B5375), RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenPlayer)
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("player_hud_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(dotColor, RoundedCornerShape(4.dp))
                    .border(1.5.dp, Color(0xAAFFFFFF), RoundedCornerShape(4.dp))
            )
            Text(
                text = state.profile.name,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 86.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        // City Teleport Pill
        HudActionPill(
            label = stringResource(R.string.action_city),
            icon = Icons.Rounded.LocationCity,
            brush = Brush.horizontalGradient(listOf(CityAmberStart, CityAmberEnd)),
            contentColor = CityAmberText,
            onClick = onTeleportCity,
            testTag = "city_button",
            compact = !isWide
        )

        // Invite Friends Pill
        HudActionPill(
            label = stringResource(R.string.action_invite),
            icon = Icons.Rounded.GroupAdd,
            brush = Brush.horizontalGradient(listOf(AccentGreenStart, AccentGreenEnd)),
            contentColor = AccentGreenDark,
            onClick = onOpenInvite,
            testTag = "invite_button",
            compact = !isWide
        )

        if (isWide) {
            HudActionPill(
                label = stringResource(R.string.action_save),
                onClick = onSave,
                testTag = "save_button"
            )
            HudActionPill(
                label = stringResource(R.string.action_load),
                onClick = onLoad,
                testTag = "load_button"
            )
            HudActionPill(
                label = stringResource(R.string.action_new_world),
                onClick = onNewWorld,
                testTag = "new_world_button"
            )
            HudActionPill(
                label = if (state.nightMode) stringResource(R.string.action_day) else stringResource(R.string.action_night),
                icon = if (state.nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                onClick = onToggleNight,
                testTag = "day_night_button"
            )
            HudActionPill(
                label = stringResource(R.string.action_rate),
                icon = Icons.Rounded.Star,
                brush = Brush.horizontalGradient(listOf(PrimaryViolet, PrimaryBlue)),
                contentColor = Color.White,
                onClick = onOpenRate,
                testTag = "rate_button"
            )
        } else {
            // Day / Night quick icon button (48dp touch target)
            Surface(
                onClick = onToggleNight,
                color = Color(0xCC292E43),
                shape = CircleShape,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("day_night_button")
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (state.nightMode) stringResource(R.string.action_day) else stringResource(R.string.action_night),
                        tint = if (state.nightMode) GoldHighlight else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Menu button (Save, Load, New World, Rate Us)
            Surface(
                onClick = onOpenMenu,
                color = Color(0xCC292E43),
                shape = CircleShape,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_button")
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.cd_menu),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HudActionPill(
    label: String,
    icon: ImageVector? = null,
    brush: Brush? = null,
    contentColor: Color = Color(0xFFF5F5FF),
    compact: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(10.dp)
    val bgMod = if (brush != null) {
        Modifier.background(brush, shape)
    } else {
        Modifier
            .background(Color(0xDD292E43), shape)
            .border(1.dp, Color(0xFF464B65), shape)
    }

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .then(bgMod)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
        if (!compact || icon == null) {
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CrystalCounterPill(
    found: Int,
    total: Int,
    popToken: Int
) {
    var popped by remember { mutableStateOf(false) }
    LaunchedEffect(popToken) {
        if (popToken > 0) {
            popped = true
            delay(260)
            popped = false
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (popped) 1.24f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "crystal_pop"
    )

    Row(
        modifier = Modifier
            .scale(scale)
            .background(Color(0xAA000000), RoundedCornerShape(20.dp))
            .border(1.5.dp, Color(0xFF555555), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("crystal_counter"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(13.dp, 18.dp)) {
            val path = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height * 0.36f)
                lineTo(size.width / 2f, size.height)
                lineTo(0f, size.height * 0.36f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(DiamondCyanLight, DiamondCyan, PrimaryViolet)
                )
            )
        }
        Text(
            text = "$found / $total",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SelectedItemChip(selectedSlot: Int) {
    val item = HOTBAR_ITEMS.getOrNull(selectedSlot) ?: return
    val text = when (item) {
        is HotbarItem.Axe -> "${item.name} (Tool)"
        is HotbarItem.Block -> "${item.name} (\u221E)"
    }
    Box(
        modifier = Modifier
            .background(Color(0xAA000000), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .testTag("selected_item_label")
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HotbarStrip(
    selectedSlot: Int,
    blockIcons: Map<Byte, ImageBitmap>,
    axeIcons: Map<String, ImageBitmap>,
    onSelectSlot: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedSlot) {
        listState.animateScrollToItem((selectedSlot - 1).coerceAtLeast(0))
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(max = 760.dp)
            .background(Color(0xBB000000), RoundedCornerShape(10.dp))
            .border(2.dp, Color(0xFF555555), RoundedCornerShape(10.dp))
            .testTag("hotbar")
    ) {
        itemsIndexed(HOTBAR_ITEMS) { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (index == AXE_DEFS.size) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(2.dp)
                            .height(38.dp)
                            .background(Color(0xFF666666), RoundedCornerShape(2.dp))
                    )
                }

                val isSelected = index == selectedSlot
                val isAxe = item is HotbarItem.Axe
                val borderColor = when {
                    isSelected && isAxe -> GoldHighlight
                    isSelected -> Color.White
                    isAxe -> Color(0xFF5A4E7A)
                    else -> Color(0xFF333333)
                }
                val bmp = when (item) {
                    is HotbarItem.Axe -> axeIcons[item.def.id]
                    is HotbarItem.Block -> blockIcons[item.blockId]
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isAxe) Brush.linearGradient(listOf(Color(0xFF2A2338), Color(0xFF181B26)))
                            else Brush.linearGradient(listOf(Color(0x66000000), Color(0x66000000)))
                        )
                        .border(if (isSelected) 3.dp else 2.dp, borderColor, RoundedCornerShape(6.dp))
                        .clickable { onSelectSlot(index) }
                        .testTag("hotbar_slot_$index")
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.name,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (isAxe) 4.dp else 2.dp)
                        )
                    }
                    if (index < 9) {
                        Text(
                            text = "${index + 1}",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 3.dp, top = 1.dp)
                        )
                    }
                    if (item is HotbarItem.Axe) {
                        Text(
                            text = item.def.tag,
                            color = GoldHighlight,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 3.dp, bottom = 1.dp)
                        )
                    } else {
                        Text(
                            text = "\u221E",
                            color = AccentGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 3.dp, bottom = 0.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onStickChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stickSize = 116.dp
    val maxRadiusPx = with(LocalDensity.current) { 42.dp.toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(stickSize)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .border(2.dp, Color(0x66FFFFFF), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun update(pos: Offset) {
                        var dx = pos.x - center.x
                        var dy = pos.y - center.y
                        val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (len > maxRadiusPx) {
                            dx = dx / len * maxRadiusPx
                            dy = dy / len * maxRadiusPx
                        }
                        knobOffset = Offset(dx, dy)
                        onStickChanged(dx / maxRadiusPx, dy / maxRadiusPx)
                    }
                    update(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            change.consume()
                            update(change.position)
                        } else break
                    } while (true)
                    knobOffset = Offset.Zero
                    onStickChanged(0f, 0f)
                }
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(48.dp)
                .background(Color(0xAAFFFFFF), CircleShape)
                .border(2.dp, Color(0x55000000), CircleShape)
        )
    }
}

@Composable
private fun ActionControlsCluster(
    flyMode: Boolean,
    onJumpHeld: (Boolean) -> Unit,
    onBreak: () -> Unit,
    onPlace: () -> Unit,
    onToggleFly: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // Break / Place column
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RepeatableRoundButton(
                icon = Icons.Rounded.Hardware,
                contentDescription = stringResource(R.string.cd_break),
                tint = GoldHighlight,
                onTrigger = onBreak,
                testTag = "btn_break"
            )
            RepeatableRoundButton(
                icon = Icons.Rounded.AddBox,
                contentDescription = stringResource(R.string.cd_place),
                tint = AccentGreen,
                onTrigger = onPlace,
                testTag = "btn_place"
            )
        }

        // Fly / Jump column
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                onClick = onToggleFly,
                shape = CircleShape,
                color = if (flyMode) AccentGreen else Color(0xCC2A2F45),
                modifier = Modifier
                    .size(52.dp)
                    .border(2.dp, if (flyMode) Color.White else Color(0x88FFFFFF), CircleShape)
                    .testTag("btn_fly")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flight,
                        contentDescription = stringResource(R.string.cd_fly),
                        tint = if (flyMode) AccentGreenDark else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_fly),
                        color = if (flyMode) AccentGreenDark else Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Holdable Jump button
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC2A2F45))
                    .border(2.dp, Color(0x99FFFFFF), CircleShape)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown()
                            onJumpHeld(true)
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            onJumpHeld(false)
                        }
                    }
                    .testTag("btn_jump"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.cd_jump),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun RepeatableRoundButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onTrigger: () -> Unit,
    testTag: String
) {
    val scope = rememberCoroutineScope()
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(Color(0xCC2A2F45))
            .border(2.dp, Color(0x88FFFFFF), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    onTrigger()
                    val repeatJob = scope.launch {
                        delay(260)
                        while (true) {
                            onTrigger()
                            delay(220)
                        }
                    }
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    repeatJob.cancel()
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(26.dp)
        )
    }
}
