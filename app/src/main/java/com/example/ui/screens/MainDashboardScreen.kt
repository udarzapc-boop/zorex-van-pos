package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ZorexUiState
import com.example.ui.components.SalesSplineChart
import com.example.ui.components.ZorexBottomNavDock
import com.example.ui.components.ZorexCard
import com.example.ui.theme.*

@Composable
fun MainDashboardScreen(
    state: ZorexUiState,
    chartPoints: List<ChartDataPoint>,
    onSelectTab: (MainTab) -> Unit,
    onToggleDuty: () -> Unit,
    onSync: () -> Unit,
    onOpenPrinterSetup: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onLogout: () -> Unit,
    onSetChartRange: (SalesChartRange) -> Unit,
    onSelectChartPoint: (Int) -> Unit,
    onOpenShopHub: (Customer) -> Unit,
    onOpenAddCustomer: () -> Unit,
    onOpenQuickMenu: () -> Unit,
    onOpenSyncQueue: () -> Unit,
    onOpenDutyReport: () -> Unit,
    onOpenInvoiceReceipt: (InvoiceRecord) -> Unit,
    onOpenCollectionReceipt: (CollectionRecord) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
        ) {
            // 1. Top App Bar
            MainTopAppBar(
                repName = state.currentRep?.fullName ?: "Sales Rep",
                vehicleAndLoading = buildString {
                    val v = state.activeLoading?.vehicleNo?.ifBlank { state.currentRep?.vehicleNo } ?: ""
                    val l = state.activeLoading?.loadingId ?: ""
                    if (v.isNotBlank() && l.isNotBlank()) append("$v • $l")
                    else if (v.isNotBlank()) append(v)
                    else if (l.isNotBlank()) append(l)
                    else append("No Active Loading")
                },
                dutyOn = state.dutyOn,
                isSyncing = state.isSyncing || state.isFlushingOutbox,
                outboxCount = state.outbox.size,
                failedCount = state.failedOutboxCount,
                onToggleDuty = onToggleDuty,
                onSync = onSync,
                onPrinter = onOpenPrinterSetup,
                onApiSettings = onOpenApiSettings,
                onLogout = onLogout
            )

            // 1b. Live Online/Offline Signal & Sync Queue Bar
            SignalAndQueueStatusStrip(
                isOnline = state.isOnline,
                pendingCount = state.pendingOutboxCount,
                failedCount = state.failedOutboxCount,
                onOpenSyncQueue = onOpenSyncQueue
            )

            // 2. Top Segment Tabs (Overview | Routes & Shops | Van Stock)
            if (state.mainTab != MainTab.RECEIPTS) {
                TopSegmentTabs(
                    selectedTab = state.mainTab,
                    onSelectTab = onSelectTab
                )
            }

            // 2b. Persistent Sync Failure Alert Banner (shown whenever >= 1 bill failed to sync)
            if (state.failedOutboxCount > 0) {
                SyncFailureAlertBanner(
                    failedCount = state.failedOutboxCount,
                    onClick = onOpenSyncQueue
                )
            }

            // 2c. Duty OFF Billing Lock Banner
            if (!state.dutyOn) {
                DutyOffLockBanner(
                    hasClosedReport = state.dayEndReport != null,
                    onTurnDutyOn = onToggleDuty,
                    onViewReport = onOpenDutyReport
                )
            }

            // 3. Content Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (state.mainTab) {
                    MainTab.OVERVIEW -> OverviewTabContent(
                        state = state,
                        chartPoints = chartPoints,
                        onSetChartRange = onSetChartRange,
                        onSelectChartPoint = onSelectChartPoint,
                        onOpenInvoiceReceipt = onOpenInvoiceReceipt
                    )
                    MainTab.ROUTES_SHOPS -> RoutesShopsTabContent(
                        routes = state.routes,
                        customers = state.customers,
                        onOpenShopHub = onOpenShopHub,
                        onOpenAddCustomer = onOpenAddCustomer
                    )
                    MainTab.VAN_STOCK -> VanStockTabContent(
                        vanStock = state.vanStock,
                        loadingId = state.activeLoading?.loadingId ?: ""
                    )
                    MainTab.RECEIPTS -> ReceiptsTabContent(
                        invoices = state.invoices,
                        collections = state.collections,
                        returns = state.returns,
                        onOpenInvoiceReceipt = onOpenInvoiceReceipt,
                        onOpenCollectionReceipt = onOpenCollectionReceipt
                    )
                }
            }
        }

        // Floating Bottom Navigation Bar
        ZorexBottomNavDock(
            selectedTab = state.mainTab,
            dutyOn = state.dutyOn,
            onSelectTab = onSelectTab,
            onOpenQuickMenu = onOpenQuickMenu,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun DutyOffLockBanner(
    hasClosedReport: Boolean,
    onTurnDutyOn: () -> Unit,
    onViewReport: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AmberSoftBg,
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("duty_off_lock_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = AmberWarning,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Duty is OFF — Billing locked",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (hasClosedReport) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ZorexSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onViewReport)
                        .testTag("view_last_duty_report_button")
                ) {
                    Text(
                        text = "Report",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = RoyalViolet,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = EmeraldGreen,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onTurnDutyOn)
                    .testTag("banner_turn_duty_on_button")
            ) {
                Text(
                    text = "Turn ON",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SignalAndQueueStatusStrip(
    isOnline: Boolean,
    pendingCount: Int,
    failedCount: Int,
    onOpenSyncQueue: () -> Unit
) {
    Surface(
        color = ZorexSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Live Online / Offline Signal Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isOnline) EmeraldSoftBg else AmberSoftBg,
                modifier = Modifier.testTag("signal_status_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) EmeraldGreen else AmberWarning)
                    )
                    Text(
                        text = if (isOnline) "Online" else "Offline",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isOnline) EmeraldGreen else AmberWarning
                    )
                }
            }

            // Clickable Sync Queue Badge Button
            val queueBg = when {
                failedCount > 0 -> CoralSoftBg
                pendingCount > 0 -> AmberSoftBg
                else -> ZorexLavenderBanner
            }
            val queueFg = when {
                failedCount > 0 -> CoralOrangeDark
                pendingCount > 0 -> AmberWarning
                else -> RoyalViolet
            }
            val queueText = when {
                failedCount > 0 && pendingCount > 0 -> "Sync Queue: $failedCount Failed • $pendingCount Pending"
                failedCount > 0 -> "Sync Queue: $failedCount Failed"
                pendingCount > 0 -> "Sync Queue: $pendingCount Pending"
                else -> "Sync Queue: All Synced ✓"
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = queueBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (failedCount > 0) CoralOrange.copy(alpha = 0.45f) else ZorexLavenderBorder
                ),
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenSyncQueue)
                    .testTag("sync_queue_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (failedCount > 0) Icons.Filled.WarningAmber else Icons.Outlined.CloudDone,
                        contentDescription = "Open Sync Queue",
                        tint = queueFg,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = queueText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = queueFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncFailureAlertBanner(
    failedCount: Int,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CoralOrangeDark,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("sync_failure_alert_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "⚠️ Sync Failed: $failedCount bill(s) could not sync to ERP. Tap here to view the failed bill(s).",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "View failed bills",
                tint = Color.White
            )
        }
    }
}

@Composable
private fun MainTopAppBar(
    repName: String,
    vehicleAndLoading: String,
    dutyOn: Boolean,
    isSyncing: Boolean,
    outboxCount: Int,
    failedCount: Int,
    onToggleDuty: () -> Unit,
    onSync: () -> Unit,
    onPrinter: () -> Unit,
    onApiSettings: () -> Unit,
    onLogout: () -> Unit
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = vehicleAndLoading,
                    style = MaterialTheme.typography.labelMedium,
                    color = RoyalViolet,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Duty ON / OFF pill toggle
            Surface(
                shape = RoundedCornerShape(50),
                color = if (dutyOn) EmeraldGreen else ZorexLavenderBanner,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggleDuty)
                    .testTag("duty_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (dutyOn) Color.White else TextMuted)
                    )
                    Text(
                        text = if (dutyOn) "Duty ON" else "Duty OFF",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (dutyOn) Color.White else TextSecondary
                    )
                }
            }

            // Sync icon button with outbox badge
            Box(contentAlignment = Alignment.TopEnd) {
                IconButton(
                    onClick = onSync,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = RoyalViolet,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = "Sync ERP",
                            tint = RoyalViolet
                        )
                    }
                }
                if (outboxCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, end = 4.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (failedCount > 0) CoralOrangeDark else AmberWarning),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = outboxCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            IconButton(
                onClick = onPrinter,
                modifier = Modifier
                    .size(38.dp)
                    .testTag("printer_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Print,
                    contentDescription = "Printer Setup",
                    tint = TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onApiSettings,
                modifier = Modifier
                    .size(38.dp)
                    .testTag("api_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Server / API Settings",
                    tint = RoyalViolet,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onLogout,
                modifier = Modifier
                    .size(38.dp)
                    .testTag("logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Logout",
                    tint = CoralOrangeDark,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun TopSegmentTabs(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    val tabs = listOf(
        MainTab.OVERVIEW to "Overview",
        MainTab.ROUTES_SHOPS to "Routes & Shops",
        MainTab.VAN_STOCK to "Van Stock"
    )
    Surface(
        color = ZorexSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEach { (tab, label) ->
                val active = selectedTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(top = 10.dp)
                        .testTag("segment_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (active) RoyalViolet else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) RoyalViolet else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewTabContent(
    state: ZorexUiState,
    chartPoints: List<ChartDataPoint>,
    onSetChartRange: (SalesChartRange) -> Unit,
    onSelectChartPoint: (Int) -> Unit,
    onOpenInvoiceReceipt: (InvoiceRecord) -> Unit
) {
    val today = SafeHelpers.todayIsoDate()
    val todayInvoices = remember(state.invoices) {
        state.invoices.filter { SafeHelpers.datePart(it.date) == today }
    }
    val displayInvoices = remember(todayInvoices, state.invoices) {
        todayInvoices.ifEmpty { state.invoices.take(10) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 115.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Sales Curve Card
        item {
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Sales Performance",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (state.chartRange == SalesChartRange.TODAY) "Today's hourly curve" else "Last 7 days trend",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        color = ZorexLavenderBanner,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            RangeToggleChip(
                                label = "Today",
                                selected = state.chartRange == SalesChartRange.TODAY,
                                onClick = { onSetChartRange(SalesChartRange.TODAY) }
                            )
                            RangeToggleChip(
                                label = "Weekly",
                                selected = state.chartRange == SalesChartRange.WEEKLY,
                                onClick = { onSetChartRange(SalesChartRange.WEEKLY) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                SalesSplineChart(
                    points = chartPoints,
                    selectedIndex = state.selectedChartIndex,
                    onSelectPoint = onSelectChartPoint
                )
            }
        }

        // Dual Vibrant KPI Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Card: Today's Sales (Royal Violet)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .shadow(
                            10.dp,
                            RoundedCornerShape(24.dp),
                            ambientColor = RoyalViolet.copy(alpha = 0.25f),
                            spotColor = RoyalViolet.copy(alpha = 0.25f)
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(RoyalVioletGradient)
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TrendingUp,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Today's Sales",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Rs. ${SafeHelpers.safeMoney(state.todaySalesTotal)}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${state.todayBillsCount} bill(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                // Right Card: Cash Collected (Coral Orange)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .shadow(
                            10.dp,
                            RoundedCornerShape(24.dp),
                            ambientColor = CoralOrange.copy(alpha = 0.25f),
                            spotColor = CoralOrange.copy(alpha = 0.25f)
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(CoralOrangeGradient)
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Payments,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Cash Collected",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Rs. ${SafeHelpers.safeMoney(state.todayCashCollected)}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Wide Lavender Summary Banner
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ZorexLavenderBanner,
                border = BorderStroke(1.dp, ZorexLavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Remaining Van Stock",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${state.totalRemainingUnits} Units",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = RoyalViolet
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(38.dp)
                            .background(ZorexLavenderBorder)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp)
                    ) {
                        Text(
                            text = "Route Credit Due",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Rs. ${SafeHelpers.safeMoney(state.totalRouteCreditDue)}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = RoyalViolet,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Recent Bills List
        item {
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (todayInvoices.isNotEmpty()) "Today's Recent Bills" else "Recent Bills",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${displayInvoices.size} shown",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoyalViolet
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (displayInvoices.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No bills issued yet. Tap + below to create an invoice.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    displayInvoices.take(8).forEachIndexed { idx, inv ->
                        if (idx > 0) HorizontalDivider(color = DividerLight, modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenInvoiceReceipt(inv) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (inv.paymentType.equals("Sample", true)) ZorexLavenderBanner
                                        else if (inv.balanceDue > 0) CoralSoftBg
                                        else EmeraldSoftBg
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Receipt,
                                    contentDescription = null,
                                    tint = if (inv.paymentType.equals("Sample", true)) RoyalViolet
                                    else if (inv.balanceDue > 0) CoralOrangeDark
                                    else EmeraldGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = inv.shopName.ifBlank { inv.customerId },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${inv.invoiceId} • ${inv.paymentType} • ${SafeHelpers.shortTime(inv.timestamp)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Rs. ${SafeHelpers.safeMoney(inv.netTotal)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                if (!inv.isSynced) {
                                    Text(
                                        text = "Queued",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoralOrangeDark
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) RoyalViolet else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) Color.White else TextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun RoutesShopsTabContent(
    routes: List<RouteInfo>,
    customers: List<Customer>,
    onOpenShopHub: (Customer) -> Unit,
    onOpenAddCustomer: () -> Unit
) {
    var selectedRouteId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var routeDropdownExpanded by remember { mutableStateOf(false) }

    val filteredShops = remember(customers, selectedRouteId, searchQuery) {
        customers.filter { shop ->
            val routeOk = selectedRouteId == "ALL" || shop.routeId.equals(selectedRouteId, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                shop.shopName.lowercase().contains(q) ||
                shop.ownerName.lowercase().contains(q) ||
                shop.phone.lowercase().contains(q)
            routeOk && queryOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 115.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val selectedRouteName = if (selectedRouteId == "ALL") "All Routes (${customers.size})"
                    else routes.firstOrNull { it.routeId == selectedRouteId }?.routeName ?: selectedRouteId

                    OutlinedButton(
                        onClick = { routeDropdownExpanded = true },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ZorexLavenderBorder),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = ZorexSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("route_filter_button")
                    ) {
                        Icon(Icons.Outlined.Route, contentDescription = null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = selectedRouteName,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = TextSecondary)
                    }

                    DropdownMenu(
                        expanded = routeDropdownExpanded,
                        onDismissRequest = { routeDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Routes (${customers.size})") },
                            onClick = {
                                selectedRouteId = "ALL"
                                routeDropdownExpanded = false
                            }
                        )
                        routes.forEach { rt ->
                            DropdownMenuItem(
                                text = { Text(rt.routeName) },
                                onClick = {
                                    selectedRouteId = rt.routeId
                                    routeDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = onOpenAddCustomer,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_shop_button")
                ) {
                    Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Shop")
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search shop name, owner or phone...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = RoyalViolet) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ZorexSurface,
                    unfocusedContainerColor = ZorexSurface,
                    focusedBorderColor = RoyalViolet,
                    unfocusedBorderColor = ZorexLavenderBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shop_search_input")
            )
        }

        if (filteredShops.isEmpty()) {
            item {
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching shops found",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Try clearing the filter or tap + Add Shop",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredShops, key = { it.customerId }) { shop ->
                ShopListCard(shop = shop, onClick = { onOpenShopHub(shop) })
            }
        }
    }
}

@Composable
private fun ShopListCard(
    shop: Customer,
    onClick: () -> Unit
) {
    val hasCredit = shop.creditBalance > 0.0
    val ratio = if (shop.creditLimit > 0) (shop.creditBalance / shop.creditLimit).toFloat().coerceIn(0f, 1f) else 0f

    ZorexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_card_${shop.customerId}"),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shop.shopName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (shop.ownerName.isNotBlank()) {
                    Text(
                        text = shop.ownerName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (hasCredit) CoralSoftBg else EmeraldSoftBg
            ) {
                Text(
                    text = if (hasCredit) "Due Rs.${SafeHelpers.safeMoney(shop.creditBalance)}" else "Paid",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (hasCredit) CoralOrangeDark else EmeraldGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (shop.phone.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Phone, contentDescription = null, tint = RoyalViolet, modifier = Modifier.size(14.dp))
                    Text(shop.phone, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
            if (shop.address.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                    Text(
                        shop.address,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (shop.creditLimit > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Credit Limit Usage",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = "Limit Rs.${SafeHelpers.safeMoney(shop.creditLimit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { ratio },
                color = if (ratio >= 0.85f) CoralOrange else RoyalViolet,
                trackColor = ZorexLavenderBanner,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun VanStockTabContent(
    vanStock: List<VanStockItem>,
    loadingId: String
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(vanStock, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) vanStock
        else vanStock.filter {
            it.productName.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 115.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search van stock by product or SKU...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = RoyalViolet) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ZorexSurface,
                    unfocusedContainerColor = ZorexSurface,
                    focusedBorderColor = RoyalViolet,
                    unfocusedBorderColor = ZorexLavenderBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("van_stock_search")
            )
        }

        if (filtered.isEmpty()) {
            item {
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (loadingId.isBlank()) "No active van loading assigned" else "No matching items in van",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap Sync in the top bar after van loading is approved.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.productId }) { item ->
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.sku} • Rs.${SafeHelpers.safeMoney(item.wholesalePrice)} / ${item.unit}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (item.remainingQty > 0) EmeraldSoftBg else CoralSoftBg
                        ) {
                            Text(
                                text = "${item.remainingQty} Left",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (item.remainingQty > 0) EmeraldGreen else CoralOrangeDark,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ZorexLavenderBanner)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StockMiniStat("Loaded", item.loadedQty.toString())
                        StockMiniStat("Sold", item.soldQty.toString())
                        StockMiniStat("Free", item.freeQty.toString())
                        StockMiniStat("Sold+Free", (item.soldQty + item.freeQty).toString())
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = RoyalViolet)
    }
}

@Composable
private fun ReceiptsTabContent(
    invoices: List<InvoiceRecord>,
    collections: List<CollectionRecord>,
    returns: List<ReturnRecord>,
    onOpenInvoiceReceipt: (InvoiceRecord) -> Unit,
    onOpenCollectionReceipt: (CollectionRecord) -> Unit
) {
    var filter by remember { mutableIntStateOf(0) } // 0=Invoices, 1=Collections, 2=Returns

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 115.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == 0,
                    onClick = { filter = 0 },
                    label = { Text("Invoices (${invoices.size})") }
                )
                FilterChip(
                    selected = filter == 1,
                    onClick = { filter = 1 },
                    label = { Text("Collections (${collections.size})") }
                )
                FilterChip(
                    selected = filter == 2,
                    onClick = { filter = 2 },
                    label = { Text("Returns (${returns.size})") }
                )
            }
        }

        when (filter) {
            0 -> {
                if (invoices.isEmpty()) {
                    item { EmptyReceiptsCard("No invoices found") }
                } else {
                    items(invoices, key = { it.invoiceId }) { inv ->
                        ZorexCard(onClick = { onOpenInvoiceReceipt(inv) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.shopName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${inv.invoiceId} • ${inv.paymentType} • ${inv.timestamp}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(inv.netTotal)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RoyalViolet
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                if (collections.isEmpty()) {
                    item { EmptyReceiptsCard("No payment collections found") }
                } else {
                    items(collections, key = { it.collectionId }) { col ->
                        ZorexCard(onClick = { onOpenCollectionReceipt(col) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(col.shopName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${col.collectionId} • ${col.paymentMethod} • ${col.timestamp}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(col.amount)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldGreen
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                if (returns.isEmpty()) {
                    item { EmptyReceiptsCard("No sales returns logged in this session") }
                } else {
                    items(returns, key = { it.returnId }) { ret ->
                        ZorexCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ret.shopName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${ret.returnId} • ${ret.returnType} • ${ret.timestamp}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(ret.totalValue)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CoralOrangeDark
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
private fun EmptyReceiptsCard(text: String) {
    ZorexCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
