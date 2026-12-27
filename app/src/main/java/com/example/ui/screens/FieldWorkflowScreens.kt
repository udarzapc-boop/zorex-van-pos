package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ZorexUiState
import com.example.ui.components.ZorexCard
import com.example.ui.components.ZorexSubScreenHeader
import com.example.ui.theme.*

@Composable
fun QuickMenuScreen(
    onBack: () -> Unit,
    onSelectAction: (ActiveScreen) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Quick Actions",
            subtitle = "Choose a field transaction",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionRowCard(
                title = "New Invoice",
                subtitle = "Sell from active Van Stock (Cash or Credit)",
                icon = Icons.Filled.ReceiptLong,
                accentColor = RoyalViolet,
                bgTint = ZorexLavenderBanner,
                tag = "quick_new_invoice",
                onClick = { onSelectAction(ActiveScreen.NEW_INVOICE) }
            )
            QuickActionRowCard(
                title = "Collect Payment",
                subtitle = "Collect Cash, Cheque or Bank Transfer against Credit",
                icon = Icons.Filled.Payments,
                accentColor = EmeraldGreen,
                bgTint = EmeraldSoftBg,
                tag = "quick_collect_payment",
                onClick = { onSelectAction(ActiveScreen.COLLECT_PAYMENT) }
            )
            QuickActionRowCard(
                title = "Issue Sample",
                subtitle = "Issue free promotional samples from Van Stock",
                icon = Icons.Filled.CardGiftcard,
                accentColor = RoyalVioletDark,
                bgTint = ZorexLavenderBanner,
                tag = "quick_issue_sample",
                onClick = { onSelectAction(ActiveScreen.ISSUE_SAMPLE) }
            )
            QuickActionRowCard(
                title = "Sales Return",
                subtitle = "Log Damaged/Expired or Good Stock returns",
                icon = Icons.Filled.AssignmentReturn,
                accentColor = CoralOrangeDark,
                bgTint = CoralSoftBg,
                tag = "quick_sales_return",
                onClick = { onSelectAction(ActiveScreen.SALES_RETURN) }
            )
            QuickActionRowCard(
                title = "Add New Customer",
                subtitle = "Register a new outlet to your route & sync to ERP",
                icon = Icons.Filled.AddBusiness,
                accentColor = RoyalViolet,
                bgTint = ZorexLavenderBanner,
                tag = "quick_add_customer",
                onClick = { onSelectAction(ActiveScreen.ADD_CUSTOMER) }
            )
        }
    }
}

@Composable
private fun QuickActionRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    bgTint: Color,
    tag: String,
    onClick: () -> Unit
) {
    ZorexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bgTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
        }
    }
}

@Composable
fun ShopHubScreen(
    shop: Customer?,
    dutyOn: Boolean = true,
    onBack: () -> Unit,
    onAction: (ActiveScreen) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = shop?.shopName ?: "Shop Hub",
            subtitle = shop?.ownerName?.ifBlank { shop.phone },
            onBack = onBack
        )

        if (shop == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No shop selected", color = TextSecondary)
            }
            return
        }

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Shop Info Card
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(shop.shopName, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        if (shop.ownerName.isNotBlank()) {
                            Text("Owner: ${shop.ownerName}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        if (shop.phone.isNotBlank()) {
                            Text("Tel: ${shop.phone}", style = MaterialTheme.typography.bodyMedium, color = RoyalViolet)
                        }
                        if (shop.address.isNotBlank()) {
                            Text(shop.address, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (shop.creditBalance > 0) CoralSoftBg else EmeraldSoftBg
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("Credit Balance", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                "Rs. ${SafeHelpers.safeMoney(shop.creditBalance)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (shop.creditBalance > 0) CoralOrangeDark else EmeraldGreen
                            )
                        }
                    }
                }
                if (shop.creditLimit > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val ratio = (shop.creditBalance / shop.creditLimit).toFloat().coerceIn(0f, 1f)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Credit Limit", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("Rs. ${SafeHelpers.safeMoney(shop.creditLimit)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = if (ratio >= 0.85f) CoralOrange else RoyalViolet,
                        trackColor = ZorexLavenderBanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            if (!dutyOn) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberSoftBg,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Duty is OFF. Turn Duty ON from the main screen to unlock billing.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                    }
                }
            }

            Text(
                text = "Shop Actions",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )

            // 2x2 Large Touch Action Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubTileCard(
                    title = "New Invoice",
                    subtitle = "Create bill",
                    icon = Icons.Filled.ReceiptLong,
                    accent = RoyalViolet,
                    bg = ZorexLavenderBanner,
                    tag = "hub_new_invoice",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ActiveScreen.NEW_INVOICE) }
                )
                HubTileCard(
                    title = "Collect Payment",
                    subtitle = "Settle credit",
                    icon = Icons.Filled.Payments,
                    accent = EmeraldGreen,
                    bg = EmeraldSoftBg,
                    tag = "hub_collect_payment",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ActiveScreen.COLLECT_PAYMENT) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubTileCard(
                    title = "Issue Sample",
                    subtitle = "Free units",
                    icon = Icons.Filled.CardGiftcard,
                    accent = RoyalVioletDark,
                    bg = ZorexLavenderBanner,
                    tag = "hub_issue_sample",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ActiveScreen.ISSUE_SAMPLE) }
                )
                HubTileCard(
                    title = "Sales Return",
                    subtitle = "Damaged / Good",
                    icon = Icons.Filled.AssignmentReturn,
                    accent = CoralOrangeDark,
                    bg = CoralSoftBg,
                    tag = "hub_sales_return",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ActiveScreen.SALES_RETURN) }
                )
            }
        }
    }
}

@Composable
private fun HubTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    bg: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ZorexCard(
        modifier = modifier
            .height(142.dp)
            .testTag(tag),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

@Composable
private fun InlineShopSelector(
    customers: List<Customer>,
    selectedShop: Customer?,
    onSelectShop: (Customer) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        ZorexCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inline_shop_selector"),
            onClick = { expanded = true }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = RoyalViolet)
                    Column {
                        Text(
                            text = selectedShop?.shopName ?: "Select Customer / Shop",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selectedShop != null) TextPrimary else CoralOrangeDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedShop != null) {
                            Text(
                                text = "Credit Due: Rs. ${SafeHelpers.safeMoney(selectedShop.creditBalance)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Change Shop", tint = RoyalViolet)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 260.dp, max = 380.dp)
        ) {
            if (customers.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No customers available") },
                    onClick = { expanded = false }
                )
            } else {
                customers.forEach { shop ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(shop.shopName, fontWeight = FontWeight.SemiBold)
                                Text("Due Rs.${SafeHelpers.safeMoney(shop.creditBalance)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        },
                        onClick = {
                            onSelectShop(shop)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun NewInvoiceScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onSelectShop: (Customer) -> Unit,
    onSubmitInvoice: (Customer, List<InvoiceLine>, Double, String, Double) -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    val qtyMap = remember { mutableStateMapOf<String, Int>() }
    val freeMap = remember { mutableStateMapOf<String, Int>() }
    var search by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("0") }
    var paymentMode by remember { mutableStateOf("Cash") }
    var paidAmountText by remember { mutableStateOf("") }
    var userEditedPaid by remember { mutableStateOf(false) }

    val activeLines = remember(qtyMap.toMap(), freeMap.toMap(), state.vanStock) {
        state.vanStock.mapNotNull { item ->
            val q = qtyMap[item.productId] ?: 0
            val f = freeMap[item.productId] ?: 0
            if (q > 0 || f > 0) {
                InvoiceLine(
                    productId = item.productId,
                    productName = item.productName,
                    qty = q,
                    freeQty = f,
                    unitPrice = item.wholesalePrice,
                    lineTotal = q * item.wholesalePrice
                )
            } else null
        }
    }

    val grossTotal = activeLines.sumOf { it.lineTotal }
    val discount = SafeHelpers.safeNum(discountText).coerceIn(0.0, grossTotal)
    val netTotal = (grossTotal - discount).coerceAtLeast(0.0)

    LaunchedEffect(netTotal, paymentMode) {
        if (!userEditedPaid) {
            paidAmountText = if (paymentMode == "Cash") {
                if (netTotal > 0) String.format("%.2f", netTotal) else ""
            } else {
                "0"
            }
        }
    }

    val filteredStock = remember(state.vanStock, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) state.vanStock
        else state.vanStock.filter { it.productName.lowercase().contains(q) || it.sku.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "New Invoice",
            subtitle = state.selectedShop?.shopName ?: "Select a shop",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InlineShopSelector(
                    customers = state.customers,
                    selectedShop = state.selectedShop,
                    onSelectShop = onSelectShop
                )
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search Van Stock items...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = RoyalViolet) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ZorexSurface,
                        unfocusedContainerColor = ZorexSurface,
                        focusedBorderColor = RoyalViolet,
                        unfocusedBorderColor = ZorexLavenderBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filteredStock.isEmpty()) {
                item {
                    ZorexCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No Van Stock items available. Sync ERP data or check Active Loading.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(filteredStock, key = { it.productId }) { item ->
                    val qty = qtyMap[item.productId] ?: 0
                    val free = freeMap[item.productId] ?: 0
                    val maxPaid = (item.remainingQty - free).coerceAtLeast(0)
                    val maxFree = (item.remainingQty - qty).coerceAtLeast(0)

                    ZorexCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(item.productName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(item.wholesalePrice)} • Avail: ${item.remainingQty}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            DirectQtyStepper(
                                value = qty,
                                maxValue = maxPaid,
                                onValueChange = { newQty -> qtyMap[item.productId] = newQty },
                                onShowToast = onShowToast,
                                testTagPrefix = "inv_qty_${item.productId}"
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ZorexLavenderBanner)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Free Qty:", style = MaterialTheme.typography.labelMedium, color = RoyalViolet)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DirectQtyStepper(
                                    value = free,
                                    maxValue = maxFree,
                                    onValueChange = { newFree -> freeMap[item.productId] = newFree },
                                    onShowToast = onShowToast,
                                    compact = true,
                                    testTagPrefix = "inv_free_${item.productId}"
                                )
                                Text(
                                    "Rs. ${SafeHelpers.safeMoney(qty * item.wholesalePrice)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = RoyalViolet
                                )
                            }
                        }
                    }
                }
            }

            // Discount & Payment Card
            item {
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Payment & Totals", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("Cash", "Credit").forEach { mode ->
                            val selected = paymentMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) RoyalViolet else ZorexLavenderBanner,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        paymentMode = mode
                                        userEditedPaid = false
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else RoyalViolet
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = { Text("Discount (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = paidAmountText,
                            onValueChange = {
                                userEditedPaid = true
                                paidAmountText = it
                            },
                            label = { Text("Paid Amount (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Sticky Bottom Summary Bar
        Surface(
            color = ZorexSurface,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Net Total (${activeLines.sumOf { it.qty }} pcs)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(
                        "Rs. ${SafeHelpers.safeMoney(netTotal)}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = RoyalViolet
                    )
                }
                Button(
                    onClick = {
                        val shop = state.selectedShop
                        if (shop == null) {
                            onShowToast("Please select a shop first.", true)
                            return@Button
                        }
                        if (activeLines.isEmpty()) {
                            onShowToast("Add at least one item to issue an invoice.", true)
                            return@Button
                        }
                        val paid = SafeHelpers.safeNum(paidAmountText)
                        onSubmitInvoice(shop, activeLines, discount, paymentMode, paid)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("submit_invoice_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Issue Invoice", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CollectPaymentScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onSelectShop: (Customer) -> Unit,
    onSubmitPayment: (Customer, Double, String, String) -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    var amountText by remember(state.selectedShop?.customerId) {
        mutableStateOf(
            state.selectedShop?.creditBalance?.takeIf { it > 0 }?.let { String.format("%.2f", it) } ?: ""
        )
    }
    var method by remember { mutableStateOf("Cash") }
    var refNo by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Collect Payment",
            subtitle = state.selectedShop?.shopName ?: "Select a shop",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            InlineShopSelector(
                customers = state.customers,
                selectedShop = state.selectedShop,
                onSelectShop = onSelectShop
            )

            state.selectedShop?.let { shop ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CoralSoftBg,
                    border = BorderStroke(1.dp, CoralOrange.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Outstanding Credit", style = MaterialTheme.typography.labelMedium, color = CoralOrangeDark)
                            Text(
                                "Rs. ${SafeHelpers.safeMoney(shop.creditBalance)}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = CoralOrangeDark
                            )
                        }
                        if (shop.creditBalance > 0) {
                            FilledTonalButton(
                                onClick = { amountText = String.format("%.2f", shop.creditBalance) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Full Due")
                            }
                        }
                    }
                }
            }

            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                Text("Payment Details", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Cash", "Cheque", "Bank Transfer").forEach { m ->
                        val selected = method == m
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) RoyalViolet else ZorexLavenderBanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { method = m }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = if (m == "Bank Transfer") "Bank" else m,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else RoyalViolet
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Collected Amount (Rs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = refNo,
                    onValueChange = { refNo = it },
                    label = { Text("Reference / Cheque No (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        val shop = state.selectedShop
                        if (shop == null) {
                            onShowToast("Please select a shop first.", true)
                            return@Button
                        }
                        val amt = SafeHelpers.safeNum(amountText)
                        if (amt <= 0.0) {
                            onShowToast("Enter a valid payment amount greater than 0.", true)
                            return@Button
                        }
                        onSubmitPayment(shop, amt, method, refNo.trim())
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_payment_button")
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Confirm Payment", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun IssueSampleScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onSelectShop: (Customer) -> Unit,
    onSubmitSample: (Customer, List<InvoiceLine>) -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    val freeMap = remember { mutableStateMapOf<String, Int>() }
    val activeLines = remember(freeMap.toMap(), state.vanStock) {
        state.vanStock.mapNotNull { item ->
            val f = freeMap[item.productId] ?: 0
            if (f > 0) {
                InvoiceLine(
                    productId = item.productId,
                    productName = item.productName,
                    qty = 0,
                    freeQty = f,
                    unitPrice = 0.0,
                    lineTotal = 0.0
                )
            } else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Issue Sample",
            subtitle = state.selectedShop?.shopName ?: "Select a shop",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InlineShopSelector(
                    customers = state.customers,
                    selectedShop = state.selectedShop,
                    onSelectShop = onSelectShop
                )
            }

            items(state.vanStock, key = { it.productId }) { item ->
                val f = freeMap[item.productId] ?: 0
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.productName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Van Available: ${item.remainingQty} ${item.unit}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        DirectQtyStepper(
                            value = f,
                            maxValue = item.remainingQty,
                            onValueChange = { newFree -> freeMap[item.productId] = newFree },
                            onShowToast = onShowToast,
                            testTagPrefix = "sample_qty_${item.productId}"
                        )
                    }
                }
            }
        }

        Surface(color = ZorexSurface, shadowElevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Sample Units: ${activeLines.sumOf { it.freeQty }}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text("Net Total: Rs. 0.00", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = RoyalViolet)
                }
                Button(
                    onClick = {
                        val shop = state.selectedShop
                        if (shop == null) {
                            onShowToast("Please select a shop first.", true)
                            return@Button
                        }
                        if (activeLines.isEmpty()) {
                            onShowToast("Select at least one sample item.", true)
                            return@Button
                        }
                        onSubmitSample(shop, activeLines)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("submit_sample_button")
                ) {
                    Text("Issue Samples", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SalesReturnScreen(
    state: ZorexUiState,
    onBack: () -> Unit,
    onSelectShop: (Customer) -> Unit,
    onSubmitReturn: (Customer, List<InvoiceLine>, String, Boolean, String) -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    val returnQtyMap = remember { mutableStateMapOf<String, Int>() }
    var returnType by remember { mutableStateOf("Damaged / Expired") }
    var deductCredit by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    val catalog = remember(state.products, state.vanStock) {
        if (state.products.isNotEmpty()) state.products
        else state.vanStock.map {
            Product(it.productId, it.productName, it.sku, it.category, it.unit, it.wholesalePrice, it.retailPrice)
        }
    }

    val activeLines = remember(returnQtyMap.toMap(), catalog) {
        catalog.mapNotNull { prod ->
            val q = returnQtyMap[prod.productId] ?: 0
            if (q > 0) {
                val price = if (prod.wholesalePrice > 0) prod.wholesalePrice else prod.retailPrice
                InvoiceLine(prod.productId, prod.productName, q, 0, price, q * price)
            } else null
        }
    }
    val totalVal = activeLines.sumOf { it.lineTotal }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Sales Return",
            subtitle = state.selectedShop?.shopName ?: "Select a shop",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InlineShopSelector(
                    customers = state.customers,
                    selectedShop = state.selectedShop,
                    onSelectShop = onSelectShop
                )
            }

            item {
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Return Classification", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Damaged / Expired", "Good Stock").forEach { type ->
                            val selected = returnType == type
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) CoralOrange else ZorexLavenderBanner,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { returnType = type }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        type,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else RoyalViolet
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Deduct value from Shop Credit", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Switch(checked = deductCredit, onCheckedChange = { deductCredit = it })
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Return Reason / Notes") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
            }

            items(catalog, key = { it.productId }) { prod ->
                val q = returnQtyMap[prod.productId] ?: 0
                val price = if (prod.wholesalePrice > 0) prod.wholesalePrice else prod.retailPrice
                ZorexCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(prod.productName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Rs. ${SafeHelpers.safeMoney(price)} / ${prod.unit}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        DirectQtyStepper(
                            value = q,
                            maxValue = null,
                            onValueChange = { newRet -> returnQtyMap[prod.productId] = newRet },
                            onShowToast = onShowToast,
                            testTagPrefix = "return_qty_${prod.productId}"
                        )
                    }
                }
            }
        }

        Surface(color = ZorexSurface, shadowElevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Return Value", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(
                        "Rs. ${SafeHelpers.safeMoney(totalVal)}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = CoralOrangeDark
                    )
                }
                Button(
                    onClick = {
                        val shop = state.selectedShop
                        if (shop == null) {
                            onShowToast("Please select a shop first.", true)
                            return@Button
                        }
                        if (activeLines.isEmpty()) {
                            onShowToast("Add at least one returned item.", true)
                            return@Button
                        }
                        onSubmitReturn(shop, activeLines, returnType, deductCredit, notes.trim())
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralOrange),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("submit_return_button")
                ) {
                    Text("Log Return", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AddCustomerScreen(
    routes: List<RouteInfo>,
    onBack: () -> Unit,
    onSubmitCustomer: (shopName: String, ownerName: String, phone: String, address: String, creditLimit: Double, routeId: String) -> Unit,
    onShowToast: (String, Boolean) -> Unit
) {
    var shopName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var creditLimitText by remember { mutableStateOf("25000") }
    var selectedRouteId by remember { mutableStateOf(routes.firstOrNull()?.routeId ?: "") }
    var routeExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZorexBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZorexSubScreenHeader(
            title = "Add New Customer",
            subtitle = "Register outlet to route",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ZorexCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("Shop Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_shop_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner / Contact Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_shop_phone_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Shop Address / Town") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = creditLimitText,
                    onValueChange = { creditLimitText = it },
                    label = { Text("Credit Limit (Rs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    val routeLabel = routes.firstOrNull { it.routeId == selectedRouteId }?.routeName
                        ?: selectedRouteId.ifBlank { "Default Route" }
                    OutlinedButton(
                        onClick = { routeExpanded = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(Icons.Outlined.Route, contentDescription = null, tint = RoyalViolet)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Route: $routeLabel", color = TextPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = routeExpanded, onDismissRequest = { routeExpanded = false }) {
                        routes.forEach { rt ->
                            DropdownMenuItem(
                                text = { Text(rt.routeName) },
                                onClick = {
                                    selectedRouteId = rt.routeId
                                    routeExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        if (shopName.trim().isEmpty()) {
                            onShowToast("Shop Name is required.", true)
                            return@Button
                        }
                        onSubmitCustomer(
                            shopName,
                            ownerName,
                            phone,
                            address,
                            SafeHelpers.safeNum(creditLimitText),
                            selectedRouteId
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_customer_button")
                ) {
                    Icon(Icons.Filled.AddBusiness, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save & Sync Customer", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun DirectQtyStepper(
    value: Int,
    maxValue: Int?,
    onValueChange: (Int) -> Unit,
    onShowToast: ((String, Boolean) -> Unit)? = null,
    compact: Boolean = false,
    testTagPrefix: String = ""
) {
    var tfv by remember { mutableStateOf(TextFieldValue(value.toString())) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (!(isFocused && tfv.text.isEmpty() && value == 0) && tfv.text.toIntOrNull() != value) {
            val s = value.toString()
            tfv = TextFieldValue(s, selection = TextRange(s.length))
        }
    }

    val canIncrement = maxValue == null || value < maxValue
    val btnSize = if (compact) 32.dp else 38.dp
    val boxWidth = if (compact) 48.dp else 56.dp
    val boxHeight = if (compact) 34.dp else 38.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SmallStepBtn(
            icon = Icons.Filled.Remove,
            enabled = value > 0,
            sizeDp = btnSize,
            onClick = {
                val next = (value - 1).coerceAtLeast(0)
                onValueChange(next)
            }
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ZorexSurface,
            border = BorderStroke(
                width = if (isFocused) 2.dp else 1.5.dp,
                color = if (isFocused) RoyalViolet else if (value > 0) RoyalViolet.copy(alpha = 0.45f) else ZorexLavenderBorder
            ),
            modifier = Modifier
                .width(boxWidth)
                .height(boxHeight)
        ) {
            Box(contentAlignment = Alignment.Center) {
                BasicTextField(
                    value = tfv,
                    onValueChange = { incoming ->
                        val digits = incoming.text.filter { it.isDigit() }
                        if (digits.isEmpty()) {
                            tfv = incoming.copy(text = "")
                            onValueChange(0)
                        } else {
                            val parsed = digits.toLongOrNull() ?: 0L
                            if (maxValue != null && parsed > maxValue) {
                                val clamped = maxValue.coerceAtLeast(0)
                                val clampedStr = clamped.toString()
                                tfv = TextFieldValue(
                                    text = clampedStr,
                                    selection = TextRange(clampedStr.length)
                                )
                                onValueChange(clamped)
                                onShowToast?.invoke("Max available van stock: $clamped", true)
                            } else {
                                val safeInt = parsed.coerceIn(0L, 999999L).toInt()
                                val normalized = safeInt.toString()
                                tfv = if (normalized != incoming.text) {
                                    TextFieldValue(normalized, TextRange(normalized.length))
                                } else {
                                    incoming
                                }
                                onValueChange(safeInt)
                            }
                        }
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(RoyalViolet),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    textStyle = TextStyle(
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 14.sp else 15.sp,
                        color = if (value > 0) RoyalViolet else TextPrimary,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .onFocusChanged { focusState ->
                            val nowFocused = focusState.isFocused
                            if (nowFocused && !isFocused) {
                                tfv = tfv.copy(selection = TextRange(0, tfv.text.length))
                            } else if (!nowFocused && tfv.text.isBlank()) {
                                tfv = TextFieldValue("0", TextRange(1))
                            }
                            isFocused = nowFocused
                        }
                        .then(
                            if (testTagPrefix.isNotEmpty()) Modifier.testTag("${testTagPrefix}_input")
                            else Modifier
                        )
                )
            }
        }

        SmallStepBtn(
            icon = Icons.Filled.Add,
            enabled = canIncrement,
            sizeDp = btnSize,
            onClick = {
                if (maxValue == null || value < maxValue) {
                    onValueChange(value + 1)
                }
            }
        )
    }
}

@Composable
private fun SmallStepBtn(
    icon: ImageVector,
    enabled: Boolean,
    sizeDp: androidx.compose.ui.unit.Dp = 38.dp,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (enabled) RoyalViolet else ZorexLavenderBanner,
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) Color.White else TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
