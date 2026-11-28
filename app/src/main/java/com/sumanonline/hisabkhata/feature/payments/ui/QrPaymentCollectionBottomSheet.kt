package com.sumanonline.hisabkhata.feature.payments.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.sumanonline.hisabkhata.core.common.CurrencyFormatter
import com.sumanonline.hisabkhata.core.database.entity.CustomerEntity
import com.sumanonline.hisabkhata.core.designsystem.BorderLight
import com.sumanonline.hisabkhata.core.designsystem.GiveRed
import com.sumanonline.hisabkhata.core.designsystem.GotGreen
import com.sumanonline.hisabkhata.core.designsystem.HisabKhataTheme
import com.sumanonline.hisabkhata.core.designsystem.TextSecondary
import com.sumanonline.hisabkhata.core.designsystem.WarningAmber
import com.sumanonline.hisabkhata.core.designsystem.components.CustomerAvatar
import com.sumanonline.hisabkhata.core.designsystem.isAppDark
import com.sumanonline.hisabkhata.feature.customer.CustomerViewModel
import com.sumanonline.hisabkhata.feature.payments.model.QrPaymentRequest
import com.sumanonline.hisabkhata.feature.payments.model.QrPaymentStatus
import com.sumanonline.hisabkhata.feature.payments.notification.NotificationListenerPermissionHelper
import com.sumanonline.hisabkhata.feature.payments.util.PaymentQrPosterGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class QrAmountMode {
    OUTSTANDING_BALANCE,
    CUSTOM_AMOUNT
}

private val CollectTeal = Color(0xFF076C5A)
private val CollectTealBorder = Color(0xFF0E7C68)
private val CollectMintFill = Color(0xFFEAF7F3)
private val CollectAmountGreen = Color(0xFF0B874B)
private val CollectDueBadgeBg = Color(0xFFFDE8E8)
private val CollectDueBadgeText = Color(0xFFDC2626)

@Composable
fun QrPaymentCollectionBottomSheet(
    customer: CustomerEntity,
    viewModel: CustomerViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by viewModel.session.collectAsState()
    val activeRequest by viewModel.activePaymentRequest.collectAsState()

    val outstandingDue = remember(customer.balance) {
        if (customer.balance < 0.0) abs(customer.balance) else 0.0
    }

    var selectedMode by remember {
        mutableStateOf(if (outstandingDue > 0.0) QrAmountMode.OUTSTANDING_BALANCE else QrAmountMode.CUSTOM_AMOUNT)
    }
    var customAmountText by remember { mutableStateOf("") }
    var showCustomAmountModal by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGeneratingQr by remember { mutableStateOf(false) }
    var isSharingQr by remember { mutableStateOf(false) }
    var isSavingQr by remember { mutableStateOf(false) }
    var shareSuccessCount by remember { mutableIntStateOf(0) }
    var saveSuccessCount by remember { mutableIntStateOf(0) }
    var qrRefreshCount by remember { mutableIntStateOf(0) }
    var isManualRefreshing by remember { mutableStateOf(false) }
    var refreshSuccessCount by remember { mutableIntStateOf(0) }
    var isProcessingLedgerCredit by remember { mutableStateOf(false) }
    var currentRequestId by remember { mutableStateOf<String?>(null) }
    var customUtrInput by remember { mutableStateOf("") }
    var showManualVerifyDialog by remember { mutableStateOf(false) }

    var editUpiId by remember(session.upiId) { mutableStateOf(session.upiId) }
    var isSavingUpi by remember { mutableStateOf(false) }

    var isNotificationPermissionGranted by remember {
        mutableStateOf(NotificationListenerPermissionHelper.isPermissionGranted(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isNotificationPermissionGranted = NotificationListenerPermissionHelper.isPermissionGranted(context)
                if (isNotificationPermissionGranted) {
                    NotificationListenerPermissionHelper.requestServiceRebind(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentRequestId?.let { viewModel.cancelPaymentRequest(it) }
            viewModel.clearActivePaymentRequest()
        }
    }

    val effectiveAmount: Double = remember(selectedMode, outstandingDue, customAmountText) {
        when (selectedMode) {
            QrAmountMode.OUTSTANDING_BALANCE -> outstandingDue
            QrAmountMode.CUSTOM_AMOUNT -> customAmountText.toDoubleOrNull() ?: 0.0
        }
    }

    val merchantName = remember(session.businessName, session.displayName) {
        session.businessName.ifBlank { session.displayName.ifBlank { "HisabKhata Merchant" } }
    }

    fun closeCollectionScreen() {
        currentRequestId?.let { viewModel.cancelPaymentRequest(it) }
        viewModel.clearActivePaymentRequest()
        onDismiss()
    }

    fun triggerQrGeneration(amount: Double, isManualRefresh: Boolean = false) {
        if (session.upiId.isBlank() || amount <= 0.0) {
            qrBitmap = null
            return
        }
        if (isManualRefresh && isGeneratingQr) return

        scope.launch {
            isGeneratingQr = true
            if (isManualRefresh) {
                isManualRefreshing = true
                qrRefreshCount++
            }
            val startedAt = System.currentTimeMillis()
            val cleanName = URLEncoder.encode(merchantName, "UTF-8")
            val amountFormatted = String.format(Locale.US, "%.2f", amount)
            val note = URLEncoder.encode("Payment for ${customer.name}", "UTF-8")

            val request = viewModel.createQrPaymentRequest(
                customer = customer,
                amount = amount,
                isCustomAmount = selectedMode == QrAmountMode.CUSTOM_AMOUNT,
                upiUri = ""
            )
            currentRequestId = request.id

            val upiUri = "upi://pay?pa=${session.upiId.trim()}&pn=$cleanName&am=$amountFormatted&cu=INR&tr=${request.id}&tn=$note"

            val bmp = withContext(Dispatchers.Default) {
                generateQrBitmapSync(upiUri)
            }
            if (isManualRefresh) {
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed < 340L) {
                    delay(340L - elapsed)
                }
            }
            qrBitmap = bmp
            isGeneratingQr = false
            if (isManualRefresh) {
                isManualRefreshing = false
                refreshSuccessCount++
            }
        }
    }

    LaunchedEffect(selectedMode, effectiveAmount, session.upiId) {
        if (effectiveAmount > 0.0 && session.upiId.isNotBlank()) {
            triggerQrGeneration(effectiveAmount)
        } else {
            qrBitmap = null
        }
    }

    LaunchedEffect(activeRequest?.status) {
        if (activeRequest?.status == QrPaymentStatus.LEDGER_CREDITED) {
            viewModel.clearActivePaymentRequest()
            onDismiss()
        }
    }

    if (activeRequest?.status == QrPaymentStatus.PAYMENT_DETECTED || activeRequest?.status == QrPaymentStatus.VERIFICATION_REQUIRED) {
        FullScreenPaymentDetectedPreview(
            customer = customer,
            request = activeRequest,
            merchantUpiId = session.upiId,
            isProcessing = isProcessingLedgerCredit,
            onApprove = {
                scope.launch {
                    isProcessingLedgerCredit = true
                    val reqId = activeRequest?.id ?: currentRequestId ?: return@launch
                    val res = viewModel.confirmAndCreditQrPayment(reqId)
                    isProcessingLedgerCredit = false
                    if (res.isSuccess) {
                        viewModel.clearActivePaymentRequest()
                        onDismiss()
                        Toast.makeText(context, "Payment Approved & Ledger Credited!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed to credit ledger", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onReject = {
                scope.launch {
                    val reqId = activeRequest?.id ?: currentRequestId ?: return@launch
                    viewModel.rejectQrPayment(reqId)
                    Toast.makeText(context, "Payment marked as rejected/unverified", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    Dialog(
        onDismissRequest = {
            if (showCustomAmountModal) {
                showCustomAmountModal = false
            } else {
                closeCollectionScreen()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        val darkTheme = isAppDark
        DisposableEffect(view, darkTheme) {
            var ctx = view.context
            var activity: Activity? = null
            while (ctx is ContextWrapper) {
                if (ctx is Activity) {
                    activity = ctx
                    break
                }
                ctx = ctx.baseContext
            }
            var parent = view.parent
            var dialogWindow: android.view.Window? = (view as? DialogWindowProvider)?.window
            while (dialogWindow == null && parent != null) {
                if (parent is DialogWindowProvider) {
                    dialogWindow = parent.window
                    break
                }
                parent = parent.parent
            }
            val targetWindow = dialogWindow ?: activity?.window
            targetWindow?.let { win ->
                win.setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
                } else {
                    @Suppress("DEPRECATION")
                    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                }
                WindowCompat.setDecorFitsSystemWindows(win, false)
                val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose {}
        }

        Box(modifier = Modifier.fillMaxSize()) {
            CollectPaymentScreenContent(
                customer = customer,
                outstandingDue = outstandingDue,
                merchantName = merchantName,
                merchantUpiId = session.upiId,
                selectedMode = selectedMode,
                customAmountText = customAmountText,
                effectiveAmount = effectiveAmount,
                qrBitmap = qrBitmap,
                isGeneratingQr = isGeneratingQr,
                isSharingQr = isSharingQr,
                isSavingQr = isSavingQr,
                shareSuccessCount = shareSuccessCount,
                saveSuccessCount = saveSuccessCount,
                qrRefreshCount = qrRefreshCount,
                isManualRefreshing = isManualRefreshing,
                refreshSuccessCount = refreshSuccessCount,
                paymentStatus = activeRequest?.status ?: QrPaymentStatus.WAITING_FOR_PAYMENT,
                isNotificationPermissionGranted = isNotificationPermissionGranted,
                editUpiId = editUpiId,
                isSavingUpi = isSavingUpi,
                onEditUpiIdChange = { editUpiId = it },
                onSaveUpiId = {
                    if (editUpiId.isNotBlank() && editUpiId.contains("@")) {
                        isSavingUpi = true
                        viewModel.updateMerchantUpiId(editUpiId.trim())
                        isSavingUpi = false
                        Toast.makeText(context, "UPI ID saved successfully!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Please enter a valid UPI ID (e.g. name@bank)", Toast.LENGTH_SHORT).show()
                    }
                },
                onClose = { closeCollectionScreen() },
                onManualVerify = { showManualVerifyDialog = true },
                onRetryRejected = { triggerQrGeneration(effectiveAmount) },
                onCopyUpi = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Merchant UPI", session.upiId))
                    Toast.makeText(context, "UPI ID copied!", Toast.LENGTH_SHORT).show()
                },
                onShareQr = {
                    if (isSharingQr) return@CollectPaymentScreenContent
                    val rawBmp = qrBitmap ?: return@CollectPaymentScreenContent
                    scope.launch {
                        isSharingQr = true
                        try {
                            val contentUri = withContext(Dispatchers.IO) {
                                val posterBmp = PaymentQrPosterGenerator.generatePoster(
                                    qrBitmap = rawBmp,
                                    amount = effectiveAmount,
                                    customerName = customer.name,
                                    businessName = session.businessName.ifBlank { session.displayName }
                                )
                                val cacheDir = File(context.cacheDir, "qr")
                                cacheDir.mkdirs()
                                val file = File(cacheDir, "qr_${System.currentTimeMillis()}.png")
                                FileOutputStream(file).use { out ->
                                    posterBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Pay ${CurrencyFormatter.formatInr(effectiveAmount)} to ${session.businessName.ifBlank { session.displayName }} via UPI: ${session.upiId}"
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Payment QR"))
                            shareSuccessCount++
                        } catch (_: Exception) {
                            Toast.makeText(context, "Failed to share QR", Toast.LENGTH_SHORT).show()
                        } finally {
                            isSharingQr = false
                        }
                    }
                },
                onSaveQr = {
                    if (isSavingQr) return@CollectPaymentScreenContent
                    val rawBmp = qrBitmap ?: return@CollectPaymentScreenContent
                    scope.launch {
                        isSavingQr = true
                        try {
                            val uri = withContext(Dispatchers.IO) {
                                val posterBmp = PaymentQrPosterGenerator.generatePoster(
                                    qrBitmap = rawBmp,
                                    amount = effectiveAmount,
                                    customerName = customer.name,
                                    businessName = session.businessName.ifBlank { session.displayName }
                                )
                                saveQrToGallery(context, posterBmp, customer.name, effectiveAmount)
                            }
                            if (uri != null) {
                                saveSuccessCount++
                                Toast.makeText(context, "QR saved to Pictures/HisabKhata", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Failed to save QR image", Toast.LENGTH_SHORT).show()
                            }
                        } catch (_: Exception) {
                            Toast.makeText(context, "Failed to save QR image", Toast.LENGTH_SHORT).show()
                        } finally {
                            isSavingQr = false
                        }
                    }
                },
                onRefreshQr = { triggerQrGeneration(effectiveAmount, isManualRefresh = true) },
                onSelectDueBalance = {
                    if (outstandingDue > 0.0) {
                        selectedMode = QrAmountMode.OUTSTANDING_BALANCE
                    }
                },
                onOpenCustomAmountModal = {
                    showCustomAmountModal = true
                },
                onEnableNotificationAccess = {
                    NotificationListenerPermissionHelper.openNotificationListenerSettings(context)
                }
            )

            CustomAmountBottomSheetModal(
                visible = showCustomAmountModal,
                initialAmountText = customAmountText,
                onDismiss = { showCustomAmountModal = false },
                onGenerateQr = { newAmountText, parsedAmount ->
                    val alreadyCustomSameAmount = selectedMode == QrAmountMode.CUSTOM_AMOUNT && parsedAmount == effectiveAmount
                    customAmountText = newAmountText
                    selectedMode = QrAmountMode.CUSTOM_AMOUNT
                    showCustomAmountModal = false
                    if (alreadyCustomSameAmount) {
                        triggerQrGeneration(parsedAmount)
                    }
                }
            )
        }
    }

    if (showManualVerifyDialog) {
        AlertDialog(
            onDismissRequest = { showManualVerifyDialog = false },
            title = {
                Text("Confirm Payment Manually", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column {
                    Text(
                        text = "Verify in your bank/UPI application that ${CurrencyFormatter.formatInrClean(effectiveAmount, withSpace = false)} has been credited from ${customer.name}.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customUtrInput,
                        onValueChange = { customUtrInput = it },
                        label = { Text("Bank UTR / Ref (Optional)") },
                        placeholder = { Text("e.g. 123456789012") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showManualVerifyDialog = false
                        scope.launch {
                            isProcessingLedgerCredit = true
                            val reqId = currentRequestId ?: return@launch
                            val res = viewModel.confirmAndCreditQrPayment(reqId, customUtrInput.ifBlank { null })
                            isProcessingLedgerCredit = false
                            if (res.isSuccess) {
                                Toast.makeText(context, "Ledger Credited Successfully!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = currentRequestId != null && !isProcessingLedgerCredit,
                    colors = ButtonDefaults.buttonColors(containerColor = GotGreen)
                ) {
                    Text("Confirm & Credit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualVerifyDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CollectPaymentScreenContent(
    customer: CustomerEntity,
    outstandingDue: Double,
    merchantName: String,
    merchantUpiId: String,
    selectedMode: QrAmountMode,
    customAmountText: String,
    effectiveAmount: Double,
    qrBitmap: Bitmap?,
    isGeneratingQr: Boolean,
    paymentStatus: QrPaymentStatus,
    isNotificationPermissionGranted: Boolean,
    editUpiId: String,
    isSavingUpi: Boolean,
    onEditUpiIdChange: (String) -> Unit,
    onSaveUpiId: () -> Unit,
    onClose: () -> Unit,
    onManualVerify: () -> Unit,
    onRetryRejected: () -> Unit,
    onCopyUpi: () -> Unit,
    onShareQr: () -> Unit,
    onSaveQr: () -> Unit,
    onRefreshQr: () -> Unit,
    onSelectDueBalance: () -> Unit,
    onOpenCustomAmountModal: () -> Unit,
    onEnableNotificationAccess: () -> Unit,
    isSharingQr: Boolean = false,
    isSavingQr: Boolean = false,
    shareSuccessCount: Int = 0,
    saveSuccessCount: Int = 0,
    qrRefreshCount: Int = 0,
    isManualRefreshing: Boolean = false,
    refreshSuccessCount: Int = 0
) {
    val isDark = isAppDark
    val screenBg = if (isDark) Color(0xFF0F172A) else Color.White
    val summaryCardBg = if (isDark) Color(0xFF1E293B) else Color(0xFFF6F8FA)
    val summaryCardBorder = if (isDark) Color(0xFF334155) else Color(0xFFE5EAF0)
    val unselectedCardBg = if (isDark) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val unselectedCardBorder = if (isDark) Color(0xFF334155) else Color(0xFFDCE3EB)
    val selectedCardBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else CollectMintFill
    val primaryTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF111827)
    val secondaryTextColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF4B5563)
    val placeholderTextColor = if (isDark) Color(0xFF64748B) else Color(0xFFCBD5E1)
    val actionBtnBg = if (isDark) Color(0xFF1E293B) else Color.White

    var showSharedState by remember { mutableStateOf(false) }
    LaunchedEffect(shareSuccessCount) {
        if (shareSuccessCount > 0) {
            showSharedState = true
            delay(1600L)
            showSharedState = false
        }
    }

    var showSavedState by remember { mutableStateOf(false) }
    LaunchedEffect(saveSuccessCount) {
        if (saveSuccessCount > 0) {
            showSavedState = true
            delay(1800L)
            showSavedState = false
        }
    }

    var showRefreshedState by remember { mutableStateOf(false) }
    LaunchedEffect(refreshSuccessCount) {
        if (refreshSuccessCount > 0) {
            showRefreshedState = true
            delay(1400L)
            showRefreshedState = false
        }
    }

    val qrCardScale = remember { Animatable(1f) }
    LaunchedEffect(qrRefreshCount) {
        if (qrRefreshCount > 0) {
            qrCardScale.animateTo(0.96f, tween(110, easing = FastOutSlowInEasing))
            qrCardScale.animateTo(
                1f,
                spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val refreshIconRotation = remember { Animatable(0f) }
    LaunchedEffect(qrRefreshCount) {
        if (qrRefreshCount > 0) {
            refreshIconRotation.snapTo(0f)
            refreshIconRotation.animateTo(
                360f,
                tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
            refreshIconRotation.snapTo(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBg)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CollectTeal)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Collect Payment",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "Generate UPI QR to collect instantly",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp, bottom = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = summaryCardBg,
                border = BorderStroke(1.dp, summaryCardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CustomerAvatar(
                        name = customer.name,
                        photoUrl = customer.photoURL,
                        size = 46.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customer.name,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = customer.phone.ifBlank { "No phone registered" },
                            fontSize = 13.sp,
                            color = secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (outstandingDue > 0.0) {
                            if (isDark) Color(0xFF7F1D1D).copy(alpha = 0.4f) else CollectDueBadgeBg
                        } else {
                            if (isDark) Color(0xFF14532D).copy(alpha = 0.4f) else Color(0xFFDCFCE7)
                        }
                    ) {
                        Text(
                            text = if (outstandingDue > 0.0) "Due: ${CurrencyFormatter.formatInr(outstandingDue)}" else "Settled",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (outstandingDue > 0.0) CollectDueBadgeText else GotGreen,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (merchantUpiId.isBlank()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "UPI ID Required",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Set your merchant VPA/UPI ID (e.g. mobile@upi or name@okaxis) to generate dynamic QR codes and collect payments.",
                            fontSize = 12.sp,
                            color = Color(0xFF78350F)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = editUpiId,
                                onValueChange = onEditUpiIdChange,
                                placeholder = { Text("e.g. 9876543210@upi", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CollectTeal,
                                    unfocusedBorderColor = BorderLight
                                )
                            )
                            Button(
                                onClick = onSaveUpiId,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CollectTeal),
                                enabled = !isSavingUpi && editUpiId.isNotBlank()
                            ) {
                                Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = paymentStatus,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "payment_status_banner"
            ) { status ->
                when (status) {
                    QrPaymentStatus.PAYMENT_DETECTED,
                    QrPaymentStatus.VERIFICATION_REQUIRED,
                    QrPaymentStatus.LEDGER_CREDITED -> {
                        Box(modifier = Modifier.height(0.dp))
                    }

                    QrPaymentStatus.PAYMENT_REJECTED -> {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                            border = BorderStroke(1.dp, GiveRed)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, tint = GiveRed, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Payment marked as not received",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = GiveRed,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = onRetryRejected) {
                                    Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CollectTeal)
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = CollectTeal,
                                    trackColor = CollectTeal.copy(alpha = 0.16f),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Waiting for customer payment...",
                                    fontSize = 13.sp,
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Manual Verify",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CollectTeal,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onManualVerify)
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val qrElevation by animateDpAsState(
                targetValue = if (isManualRefreshing) 14.dp else 8.dp,
                animationSpec = tween(220),
                label = "qrElevation"
            )
            val qrBorderColor by animateColorAsState(
                targetValue = if (showRefreshedState) CollectTeal.copy(alpha = 0.45f) else Color(0xFFEAEFF5),
                animationSpec = tween(280),
                label = "qrBorder"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.73f)
                        .widthIn(min = 224.dp, max = 300.dp)
                        .graphicsLayer {
                            scaleX = qrCardScale.value
                            scaleY = qrCardScale.value
                        },
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = qrElevation,
                    border = BorderStroke(if (showRefreshedState) 1.4.dp else 0.8.dp, qrBorderColor)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = qrBitmap to qrRefreshCount,
                                transitionSpec = {
                                    (fadeIn(tween(240)) + scaleIn(
                                        initialScale = 0.90f,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.94f))
                                },
                                label = "qrBitmapTransition"
                            ) { (bitmap, _) ->
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Payment QR Code",
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (isGeneratingQr) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = CollectTeal)
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QrCode,
                                            contentDescription = null,
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(56.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (merchantUpiId.isBlank()) "Set UPI ID above" else "Tap Custom Amount",
                                            fontSize = 12.sp,
                                            color = Color(0xFF64748B),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = isManualRefreshing && qrBitmap != null,
                                enter = fadeIn(tween(140)),
                                exit = fadeOut(tween(180))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.White.copy(alpha = 0.78f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = CollectTeal,
                                        strokeWidth = 2.6.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = merchantName,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 28.dp) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = merchantUpiId.isNotBlank(), onClick = onCopyUpi)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "UPI: ${merchantUpiId.ifBlank { "Not Set" }}",
                                    fontSize = 13.sp,
                                    color = Color(0xFF475569),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (merchantUpiId.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy UPI",
                                        tint = CollectTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Amount: ${CurrencyFormatter.formatInr(effectiveAmount)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = CollectAmountGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val actionButtonsEnabled = qrBitmap != null
                QrAnimatedActionButton(
                    modifier = Modifier.weight(1f),
                    label = "Share",
                    loadingLabel = "Share",
                    successLabel = "Shared",
                    icon = Icons.Outlined.Share,
                    enabled = actionButtonsEnabled,
                    isLoading = isSharingQr,
                    isSuccess = showSharedState,
                    defaultBg = actionBtnBg,
                    isDark = isDark,
                    onClick = onShareQr
                )

                QrAnimatedActionButton(
                    modifier = Modifier.weight(1f),
                    label = "Save",
                    loadingLabel = "Save",
                    successLabel = "Saved",
                    icon = Icons.Outlined.Download,
                    enabled = actionButtonsEnabled,
                    isLoading = isSavingQr,
                    isSuccess = showSavedState,
                    defaultBg = actionBtnBg,
                    isDark = isDark,
                    onClick = onSaveQr
                )

                QrAnimatedActionButton(
                    modifier = Modifier.weight(1f),
                    label = "Refresh",
                    loadingLabel = "Refresh",
                    successLabel = "Updated",
                    icon = Icons.Outlined.Refresh,
                    enabled = effectiveAmount > 0.0,
                    isLoading = isManualRefreshing,
                    isSuccess = showRefreshedState,
                    defaultBg = actionBtnBg,
                    isDark = isDark,
                    iconRotationDegrees = refreshIconRotation.value,
                    showSpinningIconWhileLoading = true,
                    onClick = onRefreshQr
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Select payment amount",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryTextColor
                )

                Spacer(modifier = Modifier.height(12.dp))

                val dueSelected = selectedMode == QrAmountMode.OUTSTANDING_BALANCE
                val customSelected = selectedMode == QrAmountMode.CUSTOM_AMOUNT

                val dueBorderColor by animateColorAsState(
                    targetValue = if (dueSelected) CollectTeal else unselectedCardBorder,
                    animationSpec = tween(220),
                    label = "due_border"
                )
                val customBorderColor by animateColorAsState(
                    targetValue = if (customSelected) CollectTeal else unselectedCardBorder,
                    animationSpec = tween(220),
                    label = "custom_border"
                )
                val dueBgColor by animateColorAsState(
                    targetValue = if (dueSelected) selectedCardBg else unselectedCardBg,
                    animationSpec = tween(220),
                    label = "due_bg"
                )
                val customBgColor by animateColorAsState(
                    targetValue = if (customSelected) selectedCardBg else unselectedCardBg,
                    animationSpec = tween(220),
                    label = "custom_bg"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = outstandingDue > 0.0, onClick = onSelectDueBalance),
                        shape = RoundedCornerShape(14.dp),
                        color = dueBgColor,
                        border = BorderStroke(if (dueSelected) 1.5.dp else 1.dp, dueBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Due Balance",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (dueSelected) CollectTeal else secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (dueSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(CollectTeal),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = CurrencyFormatter.formatInr(outstandingDue),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (outstandingDue > 0.0) primaryTextColor else placeholderTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val parsedCustom = customAmountText.toDoubleOrNull() ?: 0.0
                    val hasValidCustomAmount = customSelected && parsedCustom > 0.0

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenCustomAmountModal),
                        shape = RoundedCornerShape(14.dp),
                        color = customBgColor,
                        border = BorderStroke(if (customSelected) 1.5.dp else 1.dp, customBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Custom Amount",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (customSelected) CollectTeal else secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (customSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(CollectTeal),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (hasValidCustomAmount) {
                                        CurrencyFormatter.formatInr(parsedCustom)
                                    } else {
                                        "Enter Amount"
                                    },
                                    fontSize = if (hasValidCustomAmount) 18.sp else 16.5.sp,
                                    fontWeight = if (hasValidCustomAmount) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (hasValidCustomAmount) primaryTextColor else placeholderTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasValidCustomAmount) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit Custom Amount",
                                        tint = CollectTeal,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isNotificationPermissionGranted) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CollectMintFill),
                    border = BorderStroke(1.dp, CollectTeal.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = CollectTeal, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Automatic Payment Detection",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CollectTeal
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Enable payment notification monitoring to detect incoming payments from GPay, PhonePe, and Paytm, matching them with this QR code.",
                            fontSize = 11.5.sp,
                            color = TextSecondary,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = GotGreen, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "100% private, on-device only",
                                    fontSize = 10.5.sp,
                                    color = TextSecondary
                                )
                            }
                            Button(
                                onClick = onEnableNotificationAccess,
                                colors = ButtonDefaults.buttonColors(containerColor = CollectTeal),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Enable Access", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrAnimatedActionButton(
    label: String,
    loadingLabel: String,
    successLabel: String,
    icon: ImageVector,
    enabled: Boolean,
    isLoading: Boolean,
    isSuccess: Boolean,
    defaultBg: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRotationDegrees: Float = 0f,
    showSpinningIconWhileLoading: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "qrActionPressScale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isSuccess -> if (isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else CollectMintFill
            isLoading -> if (isDark) Color(0xFF134E4A).copy(alpha = 0.35f) else CollectMintFill.copy(alpha = 0.65f)
            else -> defaultBg
        },
        animationSpec = tween(220),
        label = "qrActionContainer"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> CollectTealBorder.copy(alpha = 0.4f)
            isSuccess || isLoading -> CollectTeal
            else -> CollectTealBorder
        },
        animationSpec = tween(220),
        label = "qrActionBorder"
    )

    val stateKey = when {
        isLoading -> "loading"
        isSuccess -> "success"
        else -> "idle"
    }

    val currentLabel = when {
        isLoading -> loadingLabel
        isSuccess -> successLabel
        else -> label
    }

    OutlinedButton(
        onClick = {
            if (!isLoading) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        interactionSource = interactionSource,
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = CollectTeal,
            disabledContainerColor = defaultBg,
            disabledContentColor = CollectTeal.copy(alpha = 0.4f)
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
        enabled = enabled
    ) {
        AnimatedContent(
            targetState = stateKey,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                )) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.72f))
            },
            label = "qrActionIcon"
        ) { target ->
            when {
                target == "loading" && !showSpinningIconWhileLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = CollectTeal
                    )
                }
                target == "success" -> {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                rotationZ = iconRotationDegrees
                            }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(5.dp))
        AnimatedContent(
            targetState = currentLabel,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
            },
            label = "qrActionLabel"
        ) { text ->
            Text(
                text = text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomAmountBottomSheetModal(
    visible: Boolean,
    initialAmountText: String,
    onDismiss: () -> Unit,
    onGenerateQr: (String, Double) -> Unit
) {
    if (!visible) return

    val isDark = isAppDark
    val sheetBg = if (isDark) Color(0xFF1E293B) else Color.White
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    fun dismissWithAnimation(afterHide: () -> Unit) {
        keyboardController?.hide()
        scope.launch {
            try {
                sheetState.hide()
            } catch (_: Exception) {}
            afterHide()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            keyboardController?.hide()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.46f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .width(44.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFCBD5E1))
            )
        }
    ) {
        CustomAmountSheetContent(
            initialAmountText = initialAmountText,
            requestAutoFocus = true,
            onDismiss = { dismissWithAnimation(onDismiss) },
            onGenerateQr = { raw, parsed ->
                dismissWithAnimation { onGenerateQr(raw, parsed) }
            }
        )
    }
}

@Composable
private fun CustomAmountSheetContent(
    initialAmountText: String,
    requestAutoFocus: Boolean,
    onDismiss: () -> Unit,
    onGenerateQr: (String, Double) -> Unit
) {
    val isDark = isAppDark
    val sheetBg = if (isDark) Color(0xFF1E293B) else Color.White
    val sheetTitleColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val sheetSubtitleColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val cancelBorderColor = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val chipBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else CollectMintFill

    var draftText by remember(initialAmountText) { mutableStateOf(initialAmountText) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun submitAmount() {
        val parsed = draftText.toDoubleOrNull()
        if (parsed == null || parsed <= 0.0) {
            validationError = "Please enter an amount greater than ₹0"
            return
        }
        keyboardController?.hide()
        onGenerateQr(draftText, parsed)
    }

    if (requestAutoFocus) {
        LaunchedEffect(Unit) {
            delay(150)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(chipBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "₹",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = CollectTeal
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enter Custom Amount",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = sheetTitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Enter the amount you want to collect",
                    fontSize = 13.sp,
                    color = sheetSubtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(14.dp),
            color = sheetBg,
            border = BorderStroke(
                width = 1.5.dp,
                color = if (validationError != null) GiveRed else CollectTeal
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "₹",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = CollectTeal
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(Color(0xFF94A3B8))
                )
                Spacer(modifier = Modifier.width(12.dp))
                BasicTextField(
                    value = draftText,
                    onValueChange = { text ->
                        if (text.isEmpty() || text.matches(Regex("""^\d*\.?\d{0,2}$"""))) {
                            draftText = text
                            validationError = null
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sheetTitleColor
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitAmount() }
                    ),
                    cursorBrush = SolidColor(CollectTeal),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (draftText.isEmpty()) {
                                Text(
                                    text = "Enter amount",
                                    fontSize = 16.5.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                if (draftText.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            draftText = ""
                            validationError = null
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (validationError != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = validationError!!,
                fontSize = 12.sp,
                color = GiveRed,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        val quickChips = remember {
            val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
            listOf(100, 500, 1000, 2000).map { value ->
                value to "+₹${nf.format(value)}"
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickChips.forEach { (delta, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(chipBg)
                        .clickable {
                            val current = draftText.toDoubleOrNull() ?: 0.0
                            val next = current + delta
                            draftText = if (next % 1.0 == 0.0) {
                                String.format(Locale.US, "%.0f", next)
                            } else {
                                String.format(Locale.US, "%.2f", next)
                            }
                            validationError = null
                        }
                        .padding(vertical = 10.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CollectTeal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(0.86f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, cancelBorderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = sheetBg,
                    contentColor = CollectTeal
                ),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CollectTeal,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Button(
                onClick = { submitAmount() },
                modifier = Modifier
                    .weight(1.24f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CollectTeal,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate QR",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

private fun generateQrBitmapSync(content: String): Bitmap? {
    return try {
        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 512, 512)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CollectPaymentScreenPreview() {
    HisabKhataTheme {
        val sampleQr = remember {
            generateQrBitmapSync("upi://pay?pa=8514900224@upi&pn=SumanOnlineService&am=421.00&cu=INR")
        }
        CollectPaymentScreenContent(
            customer = CustomerEntity(
                id = "c1",
                userId = "u1",
                name = "Suvam Dutta",
                phone = "6294644295",
                balance = -421.0
            ),
            outstandingDue = 421.0,
            merchantName = "SumanOnlineService",
            merchantUpiId = "8514900224@upi",
            selectedMode = QrAmountMode.OUTSTANDING_BALANCE,
            customAmountText = "",
            effectiveAmount = 421.0,
            qrBitmap = sampleQr,
            isGeneratingQr = false,
            paymentStatus = QrPaymentStatus.WAITING_FOR_PAYMENT,
            isNotificationPermissionGranted = true,
            editUpiId = "",
            isSavingUpi = false,
            onEditUpiIdChange = {},
            onSaveUpiId = {},
            onClose = {},
            onManualVerify = {},
            onRetryRejected = {},
            onCopyUpi = {},
            onShareQr = {},
            onSaveQr = {},
            onRefreshQr = {},
            onSelectDueBalance = {},
            onOpenCustomAmountModal = {},
            onEnableNotificationAccess = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun CollectPaymentScreenNarrowPreview() {
    HisabKhataTheme {
        val sampleQr = remember {
            generateQrBitmapSync("upi://pay?pa=8514900224@upi&pn=SumanOnlineService&am=421.00&cu=INR")
        }
        CollectPaymentScreenContent(
            customer = CustomerEntity(
                id = "c1",
                userId = "u1",
                name = "Suvam Dutta",
                phone = "6294644295",
                balance = -421.0
            ),
            outstandingDue = 421.0,
            merchantName = "SumanOnlineService",
            merchantUpiId = "8514900224@upi",
            selectedMode = QrAmountMode.OUTSTANDING_BALANCE,
            customAmountText = "",
            effectiveAmount = 421.0,
            qrBitmap = sampleQr,
            isGeneratingQr = false,
            paymentStatus = QrPaymentStatus.WAITING_FOR_PAYMENT,
            isNotificationPermissionGranted = true,
            editUpiId = "",
            isSavingUpi = false,
            onEditUpiIdChange = {},
            onSaveUpiId = {},
            onClose = {},
            onManualVerify = {},
            onRetryRejected = {},
            onCopyUpi = {},
            onShareQr = {},
            onSaveQr = {},
            onRefreshQr = {},
            onSelectDueBalance = {},
            onOpenCustomAmountModal = {},
            onEnableNotificationAccess = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CollectPaymentCustomModalPreview() {
    HisabKhataTheme {
        val sampleQr = remember {
            generateQrBitmapSync("upi://pay?pa=8514900224@upi&pn=SumanOnlineService&am=421.00&cu=INR")
        }
        Box(modifier = Modifier.fillMaxSize()) {
            CollectPaymentScreenContent(
                customer = CustomerEntity(
                    id = "c1",
                    userId = "u1",
                    name = "Suvam Dutta",
                    phone = "6294644295",
                    balance = -421.0
                ),
                outstandingDue = 421.0,
                merchantName = "SumanOnlineService",
                merchantUpiId = "8514900224@upi",
                selectedMode = QrAmountMode.OUTSTANDING_BALANCE,
                customAmountText = "",
                effectiveAmount = 421.0,
                qrBitmap = sampleQr,
                isGeneratingQr = false,
                paymentStatus = QrPaymentStatus.WAITING_FOR_PAYMENT,
                isNotificationPermissionGranted = true,
                editUpiId = "",
                isSavingUpi = false,
                onEditUpiIdChange = {},
                onSaveUpiId = {},
                onClose = {},
                onManualVerify = {},
                onRetryRejected = {},
                onCopyUpi = {},
                onShareQr = {},
                onSaveQr = {},
                onRefreshQr = {},
                onSelectDueBalance = {},
                onOpenCustomAmountModal = {},
                onEnableNotificationAccess = {}
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.46f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = Color.White,
                    shadowElevation = 16.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFFCBD5E1))
                            )
                        }
                        CustomAmountSheetContent(
                            initialAmountText = "",
                            requestAutoFocus = false,
                            onDismiss = {},
                            onGenerateQr = { _, _ -> }
                        )
                    }
                }
            }
        }
    }
}

private fun saveQrToGallery(context: Context, bitmap: Bitmap, customerName: String, amount: Double): Uri? {
    val cleanName = customerName.replace(Regex("""[^a-zA-Z0-9]"""), "_")
    val filename = "HisabKhata_QR_${cleanName}_${System.currentTimeMillis()}.png"
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/HisabKhata")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return null
    try {
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
        return uri
    } catch (_: Exception) {
        return null
    }
}

private data class ConfettiItem(
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val color: Color,
    val rotationDeg: Float,
    val isCircle: Boolean = false
)

private val CONFETTI_PARTICLES = listOf(
    ConfettiItem(-28f, -26f, 5.5f, 2.5f, Color(0xFF06B6D4), -25f),
    ConfettiItem(-15f, -34f, 4.5f, 2.2f, Color(0xFFA855F7), 35f),
    ConfettiItem(8f, -36f, 5.5f, 2.5f, Color(0xFFF43F5E), -15f),
    ConfettiItem(22f, -32f, 4f, 4f, Color(0xFFF59E0B), 0f, isCircle = true),
    ConfettiItem(32f, -25f, 5.5f, 2.5f, Color(0xFF10B981), 28f),
    ConfettiItem(38f, -14f, 3.5f, 3.5f, Color(0xFFFB923C), 0f, isCircle = true),
    ConfettiItem(42f, 3f, 5.5f, 2.2f, Color(0xFF06B6D4), -42f),
    ConfettiItem(35f, 18f, 3.5f, 3.5f, Color(0xFFA855F7), 0f, isCircle = true),
    ConfettiItem(26f, 32f, 5f, 2.5f, Color(0xFFF43F5E), 18f),
    ConfettiItem(11f, 36f, 3.5f, 3.5f, Color(0xFF10B981), 0f, isCircle = true),
    ConfettiItem(-8f, 35f, 5f, 2.2f, Color(0xFFF59E0B), -32f),
    ConfettiItem(-24f, 30f, 5.5f, 2.5f, Color(0xFF06B6D4), 45f),
    ConfettiItem(-36f, 16f, 3.5f, 3.5f, Color(0xFFF43F5E), 0f, isCircle = true),
    ConfettiItem(-40f, -3f, 5.5f, 2.5f, Color(0xFF10B981), -22f),
    ConfettiItem(-35f, -16f, 4.5f, 2.2f, Color(0xFFFB923C), 48f),
    ConfettiItem(-18f, -22f, 3f, 3f, Color(0xFFA855F7), 0f, isCircle = true),
    ConfettiItem(23f, -19f, 3.5f, 3.5f, Color(0xFF06B6D4), 0f, isCircle = true),
    ConfettiItem(-30f, 5f, 4.5f, 2.2f, Color(0xFFF59E0B), 15f),
    ConfettiItem(28f, 7f, 5f, 2.5f, Color(0xFFF43F5E), -28f),
    ConfettiItem(-5f, -28f, 3f, 3f, Color(0xFF10B981), 0f, isCircle = true)
)

@Composable
private fun UpiDualChevronIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val pathTop = Path().apply {
            moveTo(w * 0.18f, h * 0.46f)
            lineTo(w * 0.58f, h * 0.08f)
            lineTo(w * 0.88f, h * 0.46f)
            lineTo(w * 0.68f, h * 0.46f)
            lineTo(w * 0.58f, h * 0.32f)
            lineTo(w * 0.38f, h * 0.46f)
            close()
        }
        drawPath(pathTop, color = Color(0xFFF97316))

        val pathBottom = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.58f, h * 0.92f)
            lineTo(w * 0.88f, h * 0.54f)
            lineTo(w * 0.68f, h * 0.54f)
            lineTo(w * 0.58f, h * 0.68f)
            lineTo(w * 0.38f, h * 0.54f)
            close()
        }
        drawPath(pathBottom, color = Color(0xFF16A34A))
    }
}

@Composable
private fun CelebrationBadgeWithConfetti(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "badgePulse")

    val pulseScale1 by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )

    val pulseAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alpha1"
    )

    val pulseScale2 by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(2300, delayMillis = 350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )

    val pulseAlpha2 by infiniteTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2300, delayMillis = 350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alpha2"
    )

    val orbitRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer"
    )

    val checkScale = remember { Animatable(0.1f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        checkScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.52f,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    LaunchedEffect(Unit) {
        burstProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.58f,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    Box(
        modifier = modifier.size(132.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFFDCFCE7).copy(alpha = 0.8f),
                            Color(0xFFE8F5E9).copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(72.dp)
                .scale(pulseScale2)
                .alpha(pulseAlpha2)
                .clip(CircleShape)
                .background(Color(0xFF22C55E).copy(alpha = 0.35f))
        )

        Box(
            modifier = Modifier
                .size(66.dp)
                .scale(pulseScale1)
                .alpha(pulseAlpha1)
                .clip(CircleShape)
                .background(Color(0xFF86EFAC).copy(alpha = 0.45f))
        )

        Canvas(
            modifier = Modifier
                .size(84.dp)
                .scale(checkScale.value)
                .rotate(orbitRotation)
        ) {
            drawArc(
                color = Color(0xFF86EFAC),
                startAngle = 0f,
                sweepAngle = 110f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx())
            )
            drawArc(
                color = Color(0xFF86EFAC).copy(alpha = 0.85f),
                startAngle = 145f,
                sweepAngle = 85f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx())
            )
            drawArc(
                color = Color(0xFF86EFAC).copy(alpha = 0.7f),
                startAngle = 260f,
                sweepAngle = 65f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .size(90.dp)
                .scale(checkScale.value)
                .border(1.2.dp, Color(0xFFBBF7D0).copy(alpha = 0.65f), CircleShape)
        )

        Box(
            modifier = Modifier
                .size(64.dp)
                .scale(checkScale.value)
                .shadow(8.dp, CircleShape, spotColor = Color(0xFF16A34A).copy(alpha = 0.5f))
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF22C55E), Color(0xFF16A34A))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }

        val progress = burstProgress.value
        val density = LocalDensity.current
        Canvas(modifier = Modifier.size(132.dp)) {
            val centerOffset = center
            for ((idx, p) in CONFETTI_PARTICLES.withIndex()) {
                val floatOffset = if (idx % 2 == 0) shimmerOffset else -shimmerOffset
                val currentX = centerOffset.x + with(density) { (p.xDp * 1.35f * progress).dp.toPx() } + floatOffset
                val currentY = centerOffset.y + with(density) { (p.yDp * 1.35f * progress).dp.toPx() } + (floatOffset * 0.5f)
                val pWidth = with(density) { (p.widthDp * 1.25f).dp.toPx() }
                val pHeight = with(density) { (p.heightDp * 1.25f).dp.toPx() }

                if (p.isCircle) {
                    drawCircle(
                        color = p.color.copy(alpha = (progress * 1.5f).coerceIn(0f, 1f)),
                        radius = pWidth / 2f,
                        center = Offset(currentX, currentY)
                    )
                } else {
                    rotate(
                        degrees = (p.rotationDeg * progress) + floatOffset * 3f,
                        pivot = Offset(currentX, currentY)
                    ) {
                        drawRoundRect(
                            color = p.color.copy(alpha = (progress * 1.5f).coerceIn(0f, 1f)),
                            topLeft = Offset(currentX - pWidth / 2f, currentY - pHeight / 2f),
                            size = Size(pWidth, pHeight),
                            cornerRadius = CornerRadius(2.5f, 2.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenPaymentDetectedPreview(
    customer: CustomerEntity,
    request: QrPaymentRequest?,
    merchantUpiId: String,
    isProcessing: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val detected = request?.detectedPayment
    val amount = detected?.amount ?: request?.amount ?: 0.0
    val source = detected?.sourceApp?.ifBlank { "BHIM UPI" } ?: "BHIM UPI"
    val utr = detected?.transactionRef?.ifBlank { "N/A" } ?: (request?.manualUtr?.ifBlank { "N/A" } ?: "N/A")

    val bankName = detected?.bankName?.ifBlank { null }
    val accountNum = detected?.accountNumber?.ifBlank { null }
    val bankDisplay = when {
        bankName != null && accountNum != null -> "$bankName ($accountNum)"
        bankName != null -> bankName
        accountNum != null -> "Bank Account ($accountNum)"
        else -> "State Bank of India (XX7137)"
    }

    val rawUpi = detected?.upiId?.takeIf { it.isNotBlank() }
        ?: merchantUpiId.ifBlank { "4jio@axl" }
    val upiIdDisplay = formatMaskedUpiId(rawUpi)

    val rawSender = detected?.senderName?.trim()?.ifBlank { null }
        ?: parseSenderFromNotification(detected?.rawTitle.orEmpty(), detected?.rawText.orEmpty())
    val senderNameDisplay = rawSender ?: customer.name.ifBlank { "N/A" }

    val timeFormatted = remember(detected?.timestamp) {
        val ts = detected?.timestamp ?: System.currentTimeMillis()
        SimpleDateFormat("dd-MMM-yyyy, hh:mm a", Locale.ENGLISH).format(Date(ts))
    }

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            var parent = view.parent
            var dialogWindow: android.view.Window? = (view as? DialogWindowProvider)?.window
            while (dialogWindow == null && parent != null) {
                if (parent is DialogWindowProvider) {
                    dialogWindow = parent.window
                    break
                }
                parent = parent.parent
            }
            dialogWindow?.let { win ->
                win.setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                WindowCompat.setDecorFitsSystemWindows(win, false)
            }
            onDispose {}
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFFF8FAFC)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onReject,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF1E293B),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onReject() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color(0xFF1E293B),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Close",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E293B)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    CelebrationBadgeWithConfetti()

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Payment Successfully Detected",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A),
                        textAlign = TextAlign.Center,
                        letterSpacing = (-0.4).sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Incoming UPI payment matched to customer request",
                        fontSize = 12.5.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Amount",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF64748B)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", amount)}",
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF16A34A),
                                        letterSpacing = (-0.5).sp
                                    )
                                }

                                Surface(
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFDCFCE7),
                                    border = BorderStroke(1.dp, Color(0xFF86EFAC).copy(alpha = 0.7f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF16A34A),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Detected",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = Color(0xFFF1F5F9),
                                thickness = 1.dp
                            )

                            PaymentDetailRow(
                                label = "Amount:",
                                value = "₹${String.format(Locale.US, "%.2f", amount)}",
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Payments,
                                        contentDescription = null,
                                        tint = Color(0xFF16A34A),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            PaymentDetailRow(
                                label = "Source:",
                                value = source,
                                icon = {
                                    UpiDualChevronIcon(modifier = Modifier.size(16.dp))
                                }
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            PaymentDetailRow(
                                label = "Ref / UTR:",
                                value = utr,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = Color(0xFF8B5CF6),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            PaymentDetailRow(
                                label = "Bank:",
                                value = bankDisplay,
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0284C7)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalance,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            PaymentDetailRow(
                                label = "UPI ID:",
                                value = upiIdDisplay,
                                icon = {
                                    UpiDualChevronIcon(modifier = Modifier.size(16.dp))
                                }
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            PaymentDetailRow(
                                label = "Sender Name:",
                                value = senderNameDisplay,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            PaymentDetailRow(
                                label = "Date & Time:",
                                value = timeFormatted,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFF9333EA),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF3C7).copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Verify in your bank or UPI app that money is credited before approving into ledger.",
                                fontSize = 11.sp,
                                color = Color(0xFF92400E),
                                lineHeight = 14.5.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFF8FAFC)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp, bottom = 62.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onReject,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFF1F2),
                                contentColor = Color(0xFFDC2626)
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Reject",
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reject",
                                color = Color(0xFFDC2626),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = onApprove,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF16A34A),
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 4.dp)
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Approve",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Approve",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseSenderFromNotification(title: String, text: String): String? {
    val fullText = "$title $text"
    val fromPattern = java.util.regex.Pattern.compile(
        """(?:from|by|transfer\s+from)\s+([A-Za-z0-9\s.]+?)(?:\s+(?:via|into|to|using|on|Ref|UTR|UPI|\(|\.)|$)""",
        java.util.regex.Pattern.CASE_INSENSITIVE
    )
    val fromMatcher = fromPattern.matcher(fullText)
    if (fromMatcher.find()) {
        val s = fromMatcher.group(1)?.trim()?.trimEnd('.', ',', '!', ':', '-')
        if (!s.isNullOrBlank() && s.length in 2..50 && !s.contains("account", ignoreCase = true)) {
            return s
        }
    }
    val sentPattern = java.util.regex.Pattern.compile(
        """^([A-Za-z0-9\s.]+?)\s+(?:sent you|has paid you|paid you|transferred)""",
        java.util.regex.Pattern.CASE_INSENSITIVE
    )
    val sentMatcher = sentPattern.matcher(title)
    if (sentMatcher.find()) {
        val s = sentMatcher.group(1)?.trim()?.trimEnd('.', ',', '!', ':', '-')
        if (!s.isNullOrBlank() && s.length in 2..50) {
            return s
        }
    }
    return null
}

private fun formatMaskedUpiId(rawUpi: String): String {
    val clean = rawUpi.trim()
    if (clean.isBlank()) return "XXXX4jio@axl"
    if (!clean.contains("@")) {
        return if (clean.startsWith("XXXX", ignoreCase = true)) clean else "XXXX$clean"
    }
    val parts = clean.split("@", limit = 2)
    val handle = parts[0]
    val provider = parts[1]

    return if (handle.startsWith("XXXX", ignoreCase = true)) {
        "$handle@$provider"
    } else if (handle.startsWith("XX", ignoreCase = true)) {
        "XX$handle@$provider"
    } else {
        "XXXX$handle@$provider"
    }
}

@Composable
private fun PaymentDetailRow(
    label: String,
    value: String,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier.size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = Color(0xFF475569),
                fontWeight = FontWeight.Normal,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(2.2f, fill = false)
        )
    }
}