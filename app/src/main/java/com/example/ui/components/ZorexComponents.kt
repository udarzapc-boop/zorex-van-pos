package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChartDataPoint
import com.example.data.MainTab
import com.example.data.SafeHelpers
import com.example.data.ToastMessage
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun ZorexCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = RoyalViolet.copy(alpha = 0.08f),
                spotColor = RoyalViolet.copy(alpha = 0.08f)
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = ZorexSurface,
        border = BorderStroke(1.dp, ZorexLavenderBorder.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun ZorexSubScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        color = ZorexSurface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
    }
}

@Composable
fun ZorexToastOverlay(
    toast: ToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            toast?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (msg.isError) CoralOrangeDark else TextPrimary,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .clickable(onClick = onDismiss)
                        .testTag("toast_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (msg.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (msg.isError) Color.White else EmeraldGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SalesSplineChart(
    points: List<ChartDataPoint>,
    selectedIndex: Int,
    onSelectPoint: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No sales recorded yet",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        return
    }

    val safeIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val maxVal = (points.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(100.0)
    var chartWidthPx by remember { mutableFloatStateOf(1f) }

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            val selectedPoint = points[safeIndex]
            val fractionX = if (points.size <= 1) 0.5f else safeIndex.toFloat() / (points.size - 1).toFloat()

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 34.dp, bottom = 10.dp, start = 14.dp, end = 14.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val step = if (points.size <= 1) w else w / (points.size - 1)
                            val nearest = (offset.x / step).roundToInt().coerceIn(0, points.lastIndex)
                            onSelectPoint(nearest)
                        }
                    }
            ) {
                chartWidthPx = size.width
                val w = size.width
                val h = size.height

                // Horizontal soft gridlines
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = h * frac
                    drawLine(
                        color = DividerLight,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val coords = points.mapIndexed { i, pt ->
                    val x = if (points.size == 1) w / 2f else (i.toFloat() / (points.size - 1)) * w
                    val norm = (pt.amount / maxVal).toFloat().coerceIn(0f, 1f)
                    val y = h - (norm * (h * 0.85f)) - (h * 0.05f)
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            RoyalViolet.copy(alpha = 0.24f),
                            RoyalViolet.copy(alpha = 0.01f)
                        )
                    )
                )

                drawPath(
                    path = linePath,
                    color = RoyalViolet,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Highlight selected point
                val selCoord = coords[safeIndex]
                drawLine(
                    color = RoyalViolet.copy(alpha = 0.3f),
                    start = Offset(selCoord.x, selCoord.y),
                    end = Offset(selCoord.x, h),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawCircle(
                    color = Color.White,
                    radius = 7.dp.toPx(),
                    center = selCoord
                )
                drawCircle(
                    color = RoyalViolet,
                    radius = 4.5.dp.toPx(),
                    center = selCoord
                )
            }

            // Floating Purple Tooltip Pill
            val maxW = maxWidth
            val pillOffsetX = ((maxW.value - 130f) * fractionX).coerceIn(4f, (maxW.value - 124f).coerceAtLeast(4f))
            Surface(
                color = RoyalViolet,
                shape = RoundedCornerShape(50),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .offset { IntOffset(pillOffsetX.dp.roundToPx(), 0) }
            ) {
                Text(
                    text = "Rs. ${SafeHelpers.safeMoney(selectedPoint.amount)}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == safeIndex
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) RoyalViolet else TextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectPoint(idx) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ZorexBottomNavDock(
    selectedTab: MainTab,
    dutyOn: Boolean = true,
    onSelectTab: (MainTab) -> Unit,
    onOpenQuickMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // White Floating Dock
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ZorexSurface,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, ZorexLavenderBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                DockNavItem(
                    label = "Overview",
                    icon = if (selectedTab == MainTab.OVERVIEW) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                    selected = selectedTab == MainTab.OVERVIEW,
                    tag = "nav_overview",
                    onClick = { onSelectTab(MainTab.OVERVIEW) }
                )
                DockNavItem(
                    label = "Routes",
                    icon = if (selectedTab == MainTab.ROUTES_SHOPS) Icons.Filled.Storefront else Icons.Outlined.Storefront,
                    selected = selectedTab == MainTab.ROUTES_SHOPS,
                    tag = "nav_routes",
                    onClick = { onSelectTab(MainTab.ROUTES_SHOPS) }
                )
                // Center spacer for elevated + button
                Spacer(modifier = Modifier.width(62.dp))
                DockNavItem(
                    label = "Van Stock",
                    icon = if (selectedTab == MainTab.VAN_STOCK) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2,
                    selected = selectedTab == MainTab.VAN_STOCK,
                    tag = "nav_van_stock",
                    onClick = { onSelectTab(MainTab.VAN_STOCK) }
                )
                DockNavItem(
                    label = "Receipts",
                    icon = if (selectedTab == MainTab.RECEIPTS) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                    selected = selectedTab == MainTab.RECEIPTS,
                    tag = "nav_receipts",
                    onClick = { onSelectTab(MainTab.RECEIPTS) }
                )
            }
        }

        // Elevated Circular Royal Purple '+' Button (shows lock badge when Duty OFF)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(60.dp)
                .shadow(
                    elevation = if (dutyOn) 10.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = if (dutyOn) RoyalViolet else TextMuted,
                    spotColor = if (dutyOn) RoyalViolet else TextMuted
                )
                .clip(CircleShape)
                .then(
                    if (dutyOn) Modifier.background(RoyalVioletGradient)
                    else Modifier.background(TextMuted)
                )
                .border(3.dp, ZorexSurface, CircleShape)
                .clickable(onClick = onOpenQuickMenu)
                .testTag("fab_quick_menu"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (dutyOn) Icons.Filled.Add else Icons.Filled.Lock,
                contentDescription = if (dutyOn) "Quick Actions" else "Duty OFF - Locked",
                tint = Color.White,
                modifier = Modifier.size(if (dutyOn) 30.dp else 24.dp)
            )
        }
    }
}

@Composable
private fun DockNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) RoyalViolet else TextMuted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp
            ),
            color = if (selected) RoyalViolet else TextMuted,
            maxLines = 1
        )
    }
}
