package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OutboxItem
import com.example.data.OutboxStatus
import com.example.data.SafeHelpers
import com.example.ui.ZorexUiState
import com.example.ui.components.ZorexCard
import com.example.ui.components.ZorexSubScreenHeader
import com.example.ui.theme.*

@Composable
fun SyncQueueScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onSyncAllNow: () -> Unit,
    onRetryItem: (String) -> Unit,
    onViewBill: (OutboxItem) -> Unit
) {
    val failedItems = state.outbox.filter { it.status == OutboxStatus.FAILED }
    val pendingItems = state.outbox.filter { it.status == OutboxStatus.PENDING }
    val isBusy = state.isFlushingOutbox || state.isSyncing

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
            ZorexSubScreenHeader(
                title = "Sync Queue & Failed Bills",
                subtitle = if (state.isOnline) "Signal: Online" else "Signal: Offline",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Summary & Sync All Now Card
                item {
                    ZorexCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (state.isOnline) EmeraldGreen else AmberWarning)
                                )
                                Text(
                                    text = if (state.isOnline) "Online — Auto-Sync Active" else "Offline — Queued on Phone",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ZorexLavenderBanner
                            ) {
                                Text(
                                    text = "${state.outbox.size} total",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RoyalViolet,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (failedItems.isNotEmpty()) CoralSoftBg else ZorexBackground,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Failed Bills",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = failedItems.size.toString(),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (failedItems.isNotEmpty()) CoralOrangeDark else TextPrimary
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (pendingItems.isNotEmpty()) AmberSoftBg else ZorexBackground,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Pending Offline",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = pendingItems.size.toString(),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (pendingItems.isNotEmpty()) AmberWarning else TextPrimary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onSyncAllNow,
                            enabled = state.outbox.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalViolet,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sync_all_now_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Syncing to ERP...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sync All Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (state.outbox.isEmpty()) {
                    item {
                        ZorexCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = EmeraldSoftBg,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CloudDone,
                                            contentDescription = null,
                                            tint = EmeraldGreen,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "All Bills Synced to ERP",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "No failed uploads or offline pending bills in queue.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Section 1: Failed Bills (Needs Attention)
                if (failedItems.isNotEmpty()) {
                    item {
                        SectionHeaderRow(
                            title = "Failed Bills (Needs Attention)",
                            count = failedItems.size,
                            badgeBg = CoralSoftBg,
                            badgeFg = CoralOrangeDark
                        )
                    }
                    items(failedItems, key = { it.id }) { item ->
                        OutboxQueueCard(
                            item = item,
                            isFailed = true,
                            isBusy = isBusy,
                            onViewBill = { onViewBill(item) },
                            onRetrySync = { onRetryItem(item.id) }
                        )
                    }
                }

                // Section 2: Pending Offline Bills (Waiting for Signal)
                if (pendingItems.isNotEmpty()) {
                    item {
                        SectionHeaderRow(
                            title = "Pending Offline Bills (Waiting for Signal)",
                            count = pendingItems.size,
                            badgeBg = AmberSoftBg,
                            badgeFg = AmberWarning
                        )
                    }
                    items(pendingItems, key = { it.id }) { item ->
                        OutboxQueueCard(
                            item = item,
                            isFailed = false,
                            isBusy = isBusy,
                            onViewBill = { onViewBill(item) },
                            onRetrySync = { onRetryItem(item.id) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    count: Int,
    badgeBg: Color,
    badgeFg: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = badgeBg
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun OutboxQueueCard(
    item: OutboxItem,
    isFailed: Boolean,
    isBusy: Boolean,
    onViewBill: () -> Unit,
    onRetrySync: () -> Unit
) {
    val borderColor = if (isFailed) CoralOrangeDark else ZorexLavenderBorder
    val statusBg = if (isFailed) CoralSoftBg else AmberSoftBg
    val statusFg = if (isFailed) CoralOrangeDark else AmberWarning
    val statusLabel = if (isFailed) "FAILED" else "PENDING OFFLINE"

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ZorexSurface,
        border = BorderStroke(if (isFailed) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.docNumber.ifBlank { item.id },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ZorexLavenderBanner
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RoyalViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.shopName.ifBlank { "Shop Transaction" },
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.createdAt,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (item.amount > 0.0) {
                    Text(
                        text = "Rs. ${SafeHelpers.safeMoney(item.amount)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isFailed) CoralOrangeDark else RoyalViolet
                    )
                }
            }

            if (item.itemSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.itemSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isFailed) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CoralSoftBg,
                    border = BorderStroke(1.dp, CoralOrange.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = CoralOrangeDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = item.errorReason.ifBlank { "Server rejected this transaction." },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = CoralOrangeDark
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (item.receiptData != null) {
                    OutlinedButton(
                        onClick = onViewBill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("view_failed_bill_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = RoyalViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Bill", color = RoyalViolet, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onRetrySync,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFailed) CoralOrangeDark else RoyalViolet,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("retry_sync_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFailed) "Retry Sync" else "Sync Now",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
