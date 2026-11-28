package com.sumanonline.hisabkhata.feature.autoreminder

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sumanonline.hisabkhata.R
import com.sumanonline.hisabkhata.core.common.CurrencyFormatter
import com.sumanonline.hisabkhata.core.common.DateUtils
import com.sumanonline.hisabkhata.core.database.entity.CustomerEntity
import com.sumanonline.hisabkhata.core.designsystem.BorderLight
import com.sumanonline.hisabkhata.core.designsystem.BrandBlue
import com.sumanonline.hisabkhata.core.designsystem.BrandBlueLight
import com.sumanonline.hisabkhata.core.designsystem.GiveRed
import com.sumanonline.hisabkhata.core.designsystem.GotGreen
import com.sumanonline.hisabkhata.core.designsystem.PageBackground
import com.sumanonline.hisabkhata.core.designsystem.SurfaceWhite
import com.sumanonline.hisabkhata.core.designsystem.TextPrimary
import com.sumanonline.hisabkhata.core.designsystem.TextSecondary
import com.sumanonline.hisabkhata.core.designsystem.WarningAmber
import com.sumanonline.hisabkhata.core.designsystem.components.AppBottomBar
import com.sumanonline.hisabkhata.core.designsystem.components.AppTopBar
import com.sumanonline.hisabkhata.core.designsystem.components.BottomTab
import com.sumanonline.hisabkhata.core.designsystem.isAppDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoReminderScreen(
    viewModel: AutoReminderViewModel,
    onTabSelected: (BottomTab) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onNavigateToLedger: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val rules by viewModel.rules.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val awaitingCustomers by viewModel.awaitingCustomers.collectAsState()
    val dispatchedLogs by viewModel.dispatchedLogs.collectAsState()
    val groupedMailReports by viewModel.groupedMailReports.collectAsState()
    val expandedMonthKeys by viewModel.expandedMonthKeys.collectAsState()
    val expandedDayKeys by viewModel.expandedDayKeys.collectAsState()
    val isRunningBatch by viewModel.isRunningBatch.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val sendingCustomerId by viewModel.sendingCustomerId.collectAsState()
    val resendingLogId by viewModel.resendingLogId.collectAsState()

    var showEditRulesSheet by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshRealtimeData(syncCustomers = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(30.seconds)
            viewModel.refreshRealtimeData(syncCustomers = true)
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Payment Reminders",
                subtitle = "Automated customer dues & reports",
                leadingContent = {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo_round),
                        contentDescription = "HisabKhata Logo",
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onNavigateBack() }
                    )
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshRealtimeData(syncCustomers = true) },
                        enabled = !isRefreshing && !isRunningBatch,
                        modifier = Modifier.size(32.dp)
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh reminders",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Button(
                        onClick = {
                            viewModel.runBatchNow { successes, failures ->
                                val message = when {
                                    successes > 0 && failures > 0 ->
                                        "Dispatched $successes reminders ($failures failed)."
                                    successes > 0 ->
                                        "Batch run complete! $successes reminder email${if (successes == 1) "" else "s"} dispatched."
                                    failures > 0 ->
                                        "Failed to send $failures reminder email${if (failures == 1) "" else "s"}."
                                    else ->
                                        "No customers with valid email awaiting reminders."
                                }
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = stats.eligibleEmailCount > 0 && !isRunningBatch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = BrandBlue,
                            disabledContainerColor = Color.White.copy(alpha = 0.5f),
                            disabledContentColor = BrandBlue.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        if (isRunningBatch) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = BrandBlue
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Running…",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandBlue
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = BrandBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Run Now (${stats.eligibleEmailCount})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandBlue
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            AppBottomBar(
                currentTab = BottomTab.MORE,
                onTabSelected = onTabSelected
            )
        },
        containerColor = PageBackground
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "cron_status_card") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    AutomatedDailyDuesCard(
                        rules = rules,
                        onToggleCron = { viewModel.toggleCronActive(it) },
                        onEditRulesClick = { showEditRulesSheet = true }
                    )
                }
            }

            item(key = "kpi_metrics_grid") {
                val deliveryRateText = if (stats.dispatchedCount == 0) "—" else "${stats.deliveryRate}%"
                val deliveryRateColor = when {
                    stats.dispatchedCount == 0 -> TextPrimary
                    stats.deliveryRate >= 80 -> GotGreen
                    stats.deliveryRate >= 50 -> WarningAmber
                    else -> GiveRed
                }
                val deliverySubtitle = if (stats.dispatchedCount == 0) {
                    "No dispatches yet"
                } else {
                    "${stats.deliveredCount} of ${stats.dispatchedCount} delivered"
                }
                val dispatchedSubtitle = if (stats.dispatchedCount == 0) {
                    "No logs saved yet"
                } else if (stats.failedCount > 0) {
                    "${stats.deliveredCount} sent • ${stats.failedCount} failed"
                } else {
                    "All logs synced"
                }
                val remindedDuesSubtitle = if (stats.remindedCustomerCount > 0) {
                    val plural = if (stats.remindedCustomerCount == 1) "" else "s"
                    "${stats.remindedCustomerCount} active customer$plural"
                } else {
                    "Customer receivables"
                }
                val awaitingSubtitle = if (stats.awaitingCount == stats.eligibleEmailCount) {
                    "Ready for next run"
                } else {
                    "${stats.eligibleEmailCount} with valid email"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricKpiCard(
                            modifier = Modifier.weight(1f),
                            title = "DISPATCHED",
                            value = stats.dispatchedCount.toString(),
                            subtitle = dispatchedSubtitle,
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = null,
                                    tint = BrandBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )

                        MetricKpiCard(
                            modifier = Modifier.weight(1f),
                            title = "REMINDED DUES",
                            value = CurrencyFormatter.formatInr(stats.totalRemindedDues),
                            valueColor = if (stats.totalRemindedDues > 0.0) GiveRed else GotGreen,
                            subtitle = remindedDuesSubtitle,
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                                    contentDescription = null,
                                    tint = if (stats.totalRemindedDues > 0.0) GiveRed else GotGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricKpiCard(
                            modifier = Modifier.weight(1f),
                            title = "DELIVERY RATE",
                            value = deliveryRateText,
                            valueColor = deliveryRateColor,
                            subtitle = deliverySubtitle,
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = deliveryRateColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )

                        MetricKpiCard(
                            modifier = Modifier.weight(1f),
                            title = "AWAITING DUE",
                            value = stats.awaitingCount.toString(),
                            valueColor = Color(0xFF9333EA),
                            subtitle = awaitingSubtitle,
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = null,
                                    tint = Color(0xFF9333EA),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            item(key = "tab_switcher") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    SegmentedTabRow(
                        selectedTab = selectedTab,
                        dispatchedCount = stats.dispatchedCount,
                        awaitingCount = stats.awaitingCount,
                        onTabSelected = { viewModel.setSelectedTab(it) }
                    )
                }
            }

            if (selectedTab == AutoReminderTab.AWAITING_REMINDERS) {
                item(key = "awaiting_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Group,
                                contentDescription = null,
                                tint = Color(0xFF9333EA),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Customers with Pending Dues (${awaitingCustomers.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val allEmailsValid = awaitingCustomers.isNotEmpty() &&
                            stats.eligibleEmailCount == awaitingCustomers.size
                        val pillTint = when {
                            allEmailsValid -> GotGreen
                            stats.eligibleEmailCount > 0 -> BrandBlue
                            else -> TextSecondary
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(pillTint.copy(alpha = if (isAppDark) 0.18f else 0.10f))
                                .border(
                                    width = 0.5.dp,
                                    color = pillTint.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(50)
                                )
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = pillTint,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${stats.eligibleEmailCount}/${awaitingCustomers.size} verified",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillTint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (awaitingCustomers.isEmpty()) {
                    item(key = "empty_awaiting") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = GotGreen,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "All Clear! No Pending Reminders",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "No customers currently match the pending dues threshold.",
                                    fontSize = 12.5.sp,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = awaitingCustomers,
                        key = { it.id },
                        contentType = { "awaiting_card" }
                    ) { customer ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            val isValidRecipient = if (rules.autoEmailVerification) {
                                AutoReminderViewModel.isValidEmail(customer.email)
                            } else {
                                customer.email.isNotBlank()
                            }
                            AwaitingCustomerCard(
                                customer = customer,
                                canSend = isValidRecipient,
                                isSending = sendingCustomerId == customer.id,
                                isBusy = sendingCustomerId != null || isRunningBatch,
                                onSendRemind = {
                                    viewModel.sendSingleReminder(customer) { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onViewStatement = {
                                    onNavigateToLedger(customer.id)
                                }
                            )
                        }
                    }
                }
            } else {
                val totalDaysCount = groupedMailReports.sumOf { it.days.size }
                val areAllExpanded = groupedMailReports.isNotEmpty() &&
                    expandedMonthKeys.size == groupedMailReports.size &&
                    expandedDayKeys.size == totalDaysCount
                val hasAnyExpanded = expandedMonthKeys.isNotEmpty() || expandedDayKeys.isNotEmpty()

                item(key = "reports_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MarkEmailRead,
                                    contentDescription = null,
                                    tint = BrandBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Sent Email Logs (${dispatchedLogs.size})",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (dispatchedLogs.isNotEmpty()) {
                                Text(
                                    text = "${stats.deliveredCount} delivered",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GotGreen
                                )
                            }
                        }

                        if (groupedMailReports.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val monthWord = if (groupedMailReports.size == 1) "month" else "months"
                                val dayWord = if (totalDaysCount == 1) "day" else "days"
                                Text(
                                    text = "${groupedMailReports.size} $monthWord • $totalDaysCount $dayWord",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextSecondary
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!areAllExpanded) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(BrandBlueLight)
                                                .clickable { viewModel.expandAllReports() }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "Expand All",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BrandBlue
                                            )
                                        }
                                    }

                                    if (hasAnyExpanded) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(BorderLight.copy(alpha = 0.55f))
                                                .clickable { viewModel.collapseAllReports() }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "Collapse All",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (groupedMailReports.isEmpty()) {
                    item(key = "empty_reports") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.MarkEmailRead,
                                    contentDescription = null,
                                    tint = BrandBlue,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No Reminder Logs Yet",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Send an individual reminder or tap Run Now to dispatch reminders and record live delivery reports.",
                                    fontSize = 12.5.sp,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    groupedMailReports.forEach { monthGroup ->
                        val isMonthExpanded = monthGroup.monthKey in expandedMonthKeys
                        item(
                            key = "month_${monthGroup.monthKey}",
                            contentType = "month_header"
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .animateItem()
                            ) {
                                MonthGroupHeaderCard(
                                    monthGroup = monthGroup,
                                    isExpanded = isMonthExpanded,
                                    onToggle = { viewModel.toggleMonthExpanded(monthGroup.monthKey) }
                                )
                            }
                        }

                        if (isMonthExpanded) {
                            monthGroup.days.forEach { dayGroup ->
                                val isDayExpanded = dayGroup.dayKey in expandedDayKeys
                                item(
                                    key = "day_${dayGroup.dayKey}",
                                    contentType = "day_header"
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 24.dp, end = 16.dp)
                                            .animateItem()
                                    ) {
                                        DayGroupHeaderCard(
                                            dayGroup = dayGroup,
                                            isExpanded = isDayExpanded,
                                            onToggle = { viewModel.toggleDayExpanded(dayGroup.dayKey) }
                                        )
                                    }
                                }

                                if (isDayExpanded) {
                                    items(
                                        items = dayGroup.logs,
                                        key = { log -> "log_${dayGroup.dayKey}_${log.id}" },
                                        contentType = { "log_card" }
                                    ) { log ->
                                        Box(
                                            modifier = Modifier
                                                .padding(start = 32.dp, end = 16.dp)
                                                .animateItem()
                                        ) {
                                            DispatchedMailReportCard(
                                                log = log,
                                                isResending = resendingLogId == log.id,
                                                isBusy = resendingLogId != null || isRunningBatch,
                                                onCardClick = if (log.customerId.isNotBlank()) {
                                                    { onNavigateToLedger(log.customerId) }
                                                } else {
                                                    null
                                                },
                                                onResend = {
                                                    viewModel.resendReminder(log) { _, msg ->
                                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    }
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

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showEditRulesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var tempSchedule by remember(rules) { mutableStateOf(rules.dailyScheduleTime) }
        var tempMinDue by remember(rules) { mutableStateOf(rules.minDueAmount.toInt().toString()) }
        var tempLink by remember(rules) { mutableStateOf(rules.isStatementLinkEnabled) }
        var tempVerify by remember(rules) { mutableStateOf(rules.autoEmailVerification) }

        ModalBottomSheet(
            onDismissRequest = { showEditRulesSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Edit Cron Reminder Rules",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = { showEditRulesSheet = false },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Daily Automated Schedule",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val schedules = listOf("09:30 AM IST", "11:00 AM IST", "06:00 PM IST", "08:00 PM IST")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    schedules.forEach { s ->
                        val isSelected = tempSchedule == s
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) BrandBlue else BorderLight,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(if (isSelected) BrandBlueLight else SurfaceWhite)
                                .clickable { tempSchedule = s }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = s,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) BrandBlue else TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = tempMinDue,
                    onValueChange = { tempMinDue = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Minimum Due Threshold (₹)") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandBlue,
                        unfocusedBorderColor = BorderLight
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include Digital Statement Link",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Customer can view, download, or verify their full ledger securely online.",
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = tempLink,
                        onCheckedChange = { tempLink = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BrandBlue
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto Email Verification Check",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Ensures customers without a valid email are skipped gracefully during runs.",
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = tempVerify,
                        onCheckedChange = { tempVerify = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BrandBlue
                        )
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = {
                        val minDue = tempMinDue.toDoubleOrNull() ?: 0.0
                        viewModel.updateRules(
                            scheduleTime = tempSchedule,
                            minDue = minDue,
                            statementLink = tempLink,
                            autoVerifyEmail = tempVerify
                        )
                        showEditRulesSheet = false
                        Toast.makeText(context, "Cron reminder rules updated!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Save Rules", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AutomatedDailyDuesCard(
    rules: CronReminderRules,
    onToggleCron: (Boolean) -> Unit,
    onEditRulesClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, BorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeBg = if (rules.isCronActive) GotGreen.copy(alpha = if (isAppDark) 0.22f else 0.12f) else BorderLight.copy(alpha = 0.5f)
                    val activeColor = if (rules.isCronActive) GotGreen else TextSecondary
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(activeBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (rules.isCronActive) "• CRON ACTIVE" else "• CRON PAUSED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeColor
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, BorderLight, RoundedCornerShape(12.dp))
                            .background(SurfaceWhite)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Daily at ${rules.dailyScheduleTime}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }

                Switch(
                    checked = rules.isCronActive,
                    onCheckedChange = onToggleCron,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BrandBlue,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = BorderLight
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Automated Daily Dues Reminder",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Scans customers with pending balances (You'll Get) and sends digital ledger statements automatically.",
                fontSize = 12.5.sp,
                color = TextSecondary,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(color = BorderLight, thickness = 0.5.dp)

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Min Due: ₹${rules.minDueAmount.toInt()} • Statement Link: ${if (rules.isStatementLinkEnabled) "ON" else "OFF"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )

                Text(
                    text = "Edit Rules",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandBlue,
                    modifier = Modifier.clickable(onClick = onEditRulesClick)
                )
            }
        }
    }
}

@Composable
private fun MetricKpiCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    valueColor: Color = TextPrimary,
    subtitle: String,
    icon: @Composable () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, BorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp
                )
                icon()
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = value,
                fontSize = if (value.length > 8) 18.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SegmentedTabRow(
    selectedTab: AutoReminderTab,
    dispatchedCount: Int,
    awaitingCount: Int,
    onTabSelected: (AutoReminderTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWhite)
            .border(1.dp, BorderLight, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val isTab1 = selectedTab == AutoReminderTab.MAIL_REPORTS
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isTab1) BrandBlueLight else Color.Transparent)
                .clickable { onTabSelected(AutoReminderTab.MAIL_REPORTS) }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mail Reports",
                fontSize = 13.sp,
                fontWeight = if (isTab1) FontWeight.Bold else FontWeight.Medium,
                color = if (isTab1) BrandBlue else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isTab1) BrandBlue else BorderLight.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = dispatchedCount.toString(),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isTab1) Color.White else TextSecondary
                )
            }
        }

        val isTab2 = selectedTab == AutoReminderTab.AWAITING_REMINDERS
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isTab2) BrandBlueLight else Color.Transparent)
                .clickable { onTabSelected(AutoReminderTab.AWAITING_REMINDERS) }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Awaiting Reminders",
                fontSize = 13.sp,
                fontWeight = if (isTab2) FontWeight.Bold else FontWeight.Medium,
                color = if (isTab2) BrandBlue else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isTab2) BrandBlue else BorderLight.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = awaitingCount.toString(),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isTab2) Color.White else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun AwaitingCustomerCard(
    customer: CustomerEntity,
    canSend: Boolean,
    isSending: Boolean,
    isBusy: Boolean,
    onSendRemind: () -> Unit,
    onViewStatement: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, BorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = customer.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!customer.dueDate.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(WarningAmber.copy(alpha = if (isAppDark) 0.22f else 0.12f))
                                    .border(0.5.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Due: ${customer.dueDate}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WarningAmber
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = customer.email.ifBlank { "No email registered" },
                        fontSize = 12.sp,
                        color = if (canSend) TextSecondary else GiveRed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.formatInr(abs(customer.balance)),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = GiveRed
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "BALANCE DUE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            HorizontalDivider(color = BorderLight, thickness = 0.5.dp)

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onViewStatement)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "View Statement",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }

                OutlinedButton(
                    onClick = onSendRemind,
                    enabled = canSend && !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = BrandBlue
                    ),
                    border = BorderStroke(1.dp, BrandBlue.copy(alpha = if (canSend) 0.6f else 0.25f)),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = BrandBlue
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sending…",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            tint = if (canSend) BrandBlue else TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Remind",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchedMailReportCard(
    log: ReminderLogItem,
    isResending: Boolean,
    isBusy: Boolean,
    onCardClick: (() -> Unit)?,
    onResend: () -> Unit
) {
    val dateStr = remember(log.timestamp) {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val formatted = sdf.format(Date(log.timestamp))
        val relative = DateUtils.formatRelativeTime(log.timestamp)
        "$formatted • $relative"
    }

    val badgeColor = if (log.isDelivered) GotGreen else GiveRed
    val badgeBg = badgeColor.copy(alpha = if (isAppDark) 0.22f else 0.12f)
    val badgeText = if (log.isDelivered) "✓ Delivered" else "✕ Failed"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onCardClick != null) {
                    Modifier.clickable(onClick = onCardClick)
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, BorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.customerName.ifBlank { "Customer" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = log.customerEmail,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = BrandBlue,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = dateStr,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary
                        )
                    }
                    if (!log.isDelivered && !log.errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = log.errorMessage,
                            fontSize = 11.sp,
                            color = GiveRed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.formatInr(log.amount),
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = BorderLight, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onCardClick != null) {
                    Text(
                        text = "View Ledger",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandBlue
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                OutlinedButton(
                    onClick = onResend,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.8.dp, BorderLight),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    if (isResending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            strokeWidth = 1.8.dp,
                            color = BrandBlue
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Sending…",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandBlue
                        )
                    } else {
                        Text(
                            text = "Resend",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGroupHeaderCard(
    monthGroup: ReminderMonthGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "month_chevron_rotation"
    )
    val dayWord = if (monthGroup.days.size == 1) "day" else "days"
    val mailWord = if (monthGroup.totalCount == 1) "mail" else "mails"
    val subtitleText = buildString {
        append("${monthGroup.days.size} $dayWord • ${monthGroup.totalCount} $mailWord")
        if (monthGroup.failedCount > 0) {
            append(" • ${monthGroup.failedCount} failed")
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(
            width = if (isExpanded) 1.2.dp else 1.dp,
            color = if (isExpanded) BrandBlue.copy(alpha = 0.45f) else BorderLight
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isExpanded) BrandBlue else BrandBlueLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = if (isExpanded) Color.White else BrandBlue,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = monthGroup.label,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (monthGroup.failedCount > 0) GiveRed else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatInr(monthGroup.totalAmount),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(GotGreen.copy(alpha = if (isAppDark) 0.2f else 0.12f))
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${monthGroup.deliveredCount}/${monthGroup.totalCount}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = GotGreen
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Collapse month" else "Expand month",
                tint = if (isExpanded) BrandBlue else TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation)
            )
        }
    }
}

@Composable
private fun DayGroupHeaderCard(
    dayGroup: ReminderDayGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "day_chevron_rotation"
    )
    val logWord = if (dayGroup.logs.size == 1) "entry" else "entries"
    val subtitleText = buildString {
        append("${dayGroup.logs.size} $logWord • ${dayGroup.deliveredCount} delivered")
        if (dayGroup.failedCount > 0) {
            append(" • ${dayGroup.failedCount} failed")
        }
    }

    val cardContainerColor = if (isExpanded) {
        BrandBlue.copy(alpha = if (isAppDark) 0.14f else 0.06f).compositeOver(SurfaceWhite)
    } else {
        SurfaceWhite
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) BrandBlue.copy(alpha = 0.30f) else BorderLight
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isExpanded) BrandBlueLight else PageBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Today,
                    contentDescription = null,
                    tint = if (isExpanded) BrandBlue else TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dayGroup.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitleText,
                    fontSize = 11.sp,
                    color = if (dayGroup.failedCount > 0) GiveRed else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = CurrencyFormatter.formatInr(dayGroup.totalAmount),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1
            )

            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Collapse day" else "Expand day",
                tint = if (isExpanded) BrandBlue else TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(chevronRotation)
            )
        }
    }
}

