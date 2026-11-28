package com.sumanonline.hisabkhata.feature.customer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.sumanonline.hisabkhata.R
import com.sumanonline.hisabkhata.core.common.ImageUtils
import com.sumanonline.hisabkhata.core.database.entity.CustomerEntity
import com.sumanonline.hisabkhata.core.designsystem.BrandBlue
import com.sumanonline.hisabkhata.core.designsystem.GiveRed
import com.sumanonline.hisabkhata.core.designsystem.SurfaceWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private suspend fun saveUriToLocalCustomerPhotoFile(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
    try {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val width = bitmap.width
        val height = bitmap.height
        val targetSize = 512
        val scaled = if (width > targetSize || height > targetSize) {
            val scale = targetSize.toFloat() / maxOf(width, height)
            Bitmap.createScaledBitmap(
                bitmap,
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val dir = File(context.cacheDir, "pending_customer_photos")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "cust_photo_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
        }
        outFile
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCustomerDialog(
    existingCustomer: CustomerEntity? = null,
    onDismiss: () -> Unit,
    onUploadPhoto: (suspend (ByteArray, String) -> String?)? = null,
    onConfirm: (
        name: String,
        phone: String,
        email: String,
        openingBalance: Double,
        balanceType: String,
        type: String,
        photoUrl: String?,
        gst: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existingCustomer) { mutableStateOf(existingCustomer?.name ?: "") }
    var phone by remember(existingCustomer) {
        val raw = existingCustomer?.phone ?: ""
        val clean = if (raw.startsWith("+91")) raw.removePrefix("+91").trim()
        else if (raw.startsWith("+")) raw.removePrefix("+").trim()
        else raw.trim()
        mutableStateOf(clean)
    }
    var email by remember(existingCustomer) { mutableStateOf(existingCustomer?.email ?: "") }
    var openingBalance by remember(existingCustomer) {
        mutableStateOf(
            if (existingCustomer != null && existingCustomer.balance != 0.0) {
                Math.abs(existingCustomer.balance).toString()
            } else ""
        )
    }

    var balanceType by remember(existingCustomer) {
        mutableStateOf(
            if (existingCustomer != null && existingCustomer.balance > 0) "get" else "give"
        )
    }
    var showBalanceTypeMenu by remember { mutableStateOf(false) }

    var partyType by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.type ?: "Customer")
    }

    var photoUrl by remember(existingCustomer) {
        mutableStateOf(
            existingCustomer?.photoURL?.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            }?.takeUnless { it == com.sumanonline.hisabkhata.core.common.Constants.DEFAULT_CUSTOMER_PHOTO_URL }
        )
    }
    var localPhotoFile by remember(existingCustomer) { mutableStateOf<File?>(null) }
    var isUploadingAndSaving by remember { mutableStateOf(false) }

    var showGstAddress by remember { mutableStateOf(!existingCustomer?.gst.isNullOrBlank()) }
    var gst by remember(existingCustomer) { mutableStateOf(existingCustomer?.gst ?: "") }
    var address by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }

    var showPhotoOptionsDialog by remember { mutableStateOf(false) }
    var showPasteUrlDialog by remember { mutableStateOf(false) }
    var pastedUrlInput by remember { mutableStateOf("") }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val savedFile = saveUriToLocalCustomerPhotoFile(context, uri)
                if (savedFile != null) {
                    localPhotoFile?.delete()
                    localPhotoFile = savedFile
                    photoUrl = null
                    Toast.makeText(context, "Photo saved locally. It will upload when you save.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not read selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri: Uri? = result.data?.data
            if (contactUri != null) {
                try {
                    var resolvedName: String? = null
                    var resolvedPhone: String? = null
                    var resolvedPhoto: String? = null

                    try {
                        val projection = arrayOf(
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                        )
                        context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

                                if (nameIdx != -1) resolvedName = cursor.getString(nameIdx)
                                if (numIdx != -1) resolvedPhone = cursor.getString(numIdx)
                                if (photoIdx != -1) resolvedPhoto = cursor.getString(photoIdx)
                            }
                        }
                    } catch (_: Exception) {}

                    if (resolvedName.isNullOrBlank() || resolvedPhone.isNullOrBlank()) {
                        try {
                            context.contentResolver.query(
                                contactUri,
                                arrayOf(
                                    ContactsContract.Contacts._ID,
                                    ContactsContract.Contacts.DISPLAY_NAME,
                                    ContactsContract.Contacts.PHOTO_URI
                                ),
                                null, null, null
                            )?.use { cursor ->
                                if (cursor.moveToFirst()) {
                                    val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                                    val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                                    val photoIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)

                                    if (nameIdx != -1 && resolvedName.isNullOrBlank()) {
                                        resolvedName = cursor.getString(nameIdx)
                                    }
                                    if (photoIdx != -1 && resolvedPhoto.isNullOrBlank()) {
                                        resolvedPhoto = cursor.getString(photoIdx)
                                    }
                                    if (idIdx != -1 && resolvedPhone.isNullOrBlank()) {
                                        val contactId = cursor.getString(idIdx)
                                        context.contentResolver.query(
                                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                                            arrayOf(contactId),
                                            null
                                        )?.use { phoneCursor ->
                                            if (phoneCursor.moveToFirst()) {
                                                resolvedPhone = phoneCursor.getString(0)
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }

                    if (!resolvedName.isNullOrBlank()) {
                        name = resolvedName!!.trim()
                    }
                    if (!resolvedPhone.isNullOrBlank()) {
                        var clean = resolvedPhone!!.replace("[\\s\\-()]".toRegex(), "").trim()
                        if (clean.startsWith("+91")) {
                            clean = clean.removePrefix("+91").trim()
                        } else if (clean.startsWith("91") && clean.length == 12) {
                            clean = clean.removePrefix("91").trim()
                        } else if (clean.startsWith("0") && clean.length == 11) {
                            clean = clean.removePrefix("0").trim()
                        }
                        phone = clean
                    }
                    if (!resolvedPhoto.isNullOrBlank() && localPhotoFile == null && photoUrl.isNullOrBlank()) {
                        val contactPhotoStr = resolvedPhoto!!
                        if (contactPhotoStr.startsWith("http://", ignoreCase = true) || contactPhotoStr.startsWith("https://", ignoreCase = true)) {
                            photoUrl = contactPhotoStr
                        } else {
                            coroutineScope.launch {
                                val savedContactPhoto = saveUriToLocalCustomerPhotoFile(context, Uri.parse(contactPhotoStr))
                                if (savedContactPhoto != null) {
                                    localPhotoFile = savedContactPhoto
                                }
                            }
                        }
                    }
                    Toast.makeText(context, "Contact selected: ${name.ifBlank { phone }}", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Could not read contact: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchContactPicker() {
        try {
            val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            contactPickerLauncher.launch(intent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)
                contactPickerLauncher.launch(fallbackIntent)
            } catch (_: Exception) {
                Toast.makeText(context, "No Contacts app available on device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandBlue)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo_round),
                            contentDescription = "HisabKhata Logo",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = if (existingCustomer != null) "Edit Party" else "Add New Customer",
                                fontSize = 18.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = if (partyType.equals("Supplier", ignoreCase = true)) "Supplier Profile" else "Customer Profile",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (!isUploadingAndSaving) {
                                coroutineScope.launch {
                                    sheetState.hide()
                                    onDismiss()
                                }
                            }
                        },
                        enabled = !isUploadingAndSaving,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clickable { showPhotoOptionsDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFDCE7FE)),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewPhotoModel: Any? = localPhotoFile ?: ImageUtils.sanitizeImageSource(photoUrl)
                        if (previewPhotoModel != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(previewPhotoModel)
                                    .crossfade(true)
                                    .error(R.drawable.no_contact_image)
                                    .fallback(R.drawable.no_contact_image)
                                    .build(),
                                contentDescription = "Party Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_camera_add),
                                contentDescription = "Add Photo",
                                tint = Color(0xFF3B82F6),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.dp, Color(0xFFCBD5E1), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit photo",
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Tap to add photo",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569),
                    modifier = Modifier.clickable { showPhotoOptionsDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Party Name",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFDCE7FE),
                    modifier = Modifier.clickable { launchContactPicker() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_contact_book),
                            contentDescription = "Contacts",
                            tint = Color(0xFF1E3A8A),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Select from Contacts",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E3A8A)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Enter Party Name",
                                fontSize = 15.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            textStyle = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF0F172A)
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(BrandBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    IconButton(
                        onClick = { launchContactPicker() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_contact_book),
                            contentDescription = "Select from contacts",
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Phone Number",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    text = "(OPTIONAL)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+91",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF94A3B8))
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (phone.isEmpty()) {
                        Text(
                            text = "Enter Phone Number",
                            fontSize = 15.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    BasicTextField(
                        value = phone,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }
                            if (digits.length <= 10) {
                                phone = digits
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0F172A)
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(BrandBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                IconButton(
                    onClick = { launchContactPicker() },
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(28.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_contact_book),
                        contentDescription = "Select from contacts",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Email",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    text = "(OPTIONAL)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (email.isEmpty()) {
                    Text(
                        text = "Enter Email Address",
                        fontSize = 15.sp,
                        color = Color(0xFF64748B)
                    )
                }
                BasicTextField(
                    value = email,
                    onValueChange = { email = it },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F172A)
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(BrandBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Opening Balance",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    text = "(OPTIONAL)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "₹",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF94A3B8))
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (openingBalance.isEmpty()) {
                        Text(
                            text = "Enter amount",
                            fontSize = 15.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    BasicTextField(
                        value = openingBalance,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                openingBalance = input
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0F172A)
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(BrandBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val isGive = balanceType.equals("give", ignoreCase = true)
                Box(
                    modifier = Modifier
                        .padding(4.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isGive) Color(0xFFFEE2E2) else Color(0xFFDCFCE7))
                        .clickable { showBalanceTypeMenu = true }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isGive) "YOU GAVE" else "YOU GOT",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isGive) Color(0xFF991B1B) else Color(0xFF166534)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select Balance Type",
                            tint = if (isGive) Color(0xFF991B1B) else Color(0xFF166534),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showBalanceTypeMenu,
                        onDismissRequest = { showBalanceTypeMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "YOU GAVE (Due)",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF991B1B)
                                )
                            },
                            onClick = {
                                balanceType = "give"
                                showBalanceTypeMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "YOU GOT (Advance)",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF166534)
                                )
                            },
                            onClick = {
                                balanceType = "get"
                                showBalanceTypeMenu = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Who are they?",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                val isCustomer = partyType.equals("Customer", ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { partyType = "Customer" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCustomer) Color(0xFFDCE7FE) else Color.White,
                    border = BorderStroke(
                        width = if (isCustomer) 1.5.dp else 1.dp,
                        color = if (isCustomer) Color(0xFF1E3A8A) else Color(0xFF94A3B8)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCustomer) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF1E3A8A),
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .border(1.5.dp, Color(0xFF64748B), CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Customer",
                            fontWeight = if (isCustomer) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = Color(0xFF0F172A)
                        )
                    }
                }

                val isSupplier = partyType.equals("Supplier", ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { partyType = "Supplier" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSupplier) Color(0xFFDCE7FE) else Color.White,
                    border = BorderStroke(
                        width = if (isSupplier) 1.5.dp else 1.dp,
                        color = if (isSupplier) Color(0xFF1E3A8A) else Color(0xFF94A3B8)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSupplier) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF1E3A8A),
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .border(1.5.dp, Color(0xFF64748B), CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Supplier",
                            fontWeight = if (isSupplier) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = Color(0xFF0F172A)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showGstAddress = !showGstAddress },
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF1F5F9)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .border(1.5.dp, Color(0xFF0F172A), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Add GSTIN & Address (Optional)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        Icon(
                            imageVector = if (showGstAddress) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (showGstAddress) {
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "GSTIN Number",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(8.dp))
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (gst.isEmpty()) {
                                Text(
                                    text = "e.g. 19ABCDE1234F1Z5",
                                    fontSize = 14.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            BasicTextField(
                                value = gst,
                                onValueChange = { gst = it.uppercase() },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Next
                                ),
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF0F172A)
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Billing Address",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(8.dp))
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.TopStart
                        ) {
                            if (address.isEmpty()) {
                                Text(
                                    text = "Flat / Building / Street Address",
                                    fontSize = 14.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            BasicTextField(
                                value = address,
                                onValueChange = { address = it },
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF0F172A)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pincode",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF475569)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(8.dp))
                                        .background(Color.White, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (pincode.isEmpty()) {
                                        Text("Pincode", fontSize = 14.sp, color = Color(0xFF94A3B8))
                                    }
                                    BasicTextField(
                                        value = pincode,
                                        onValueChange = { pincode = it.filter { c -> c.isDigit() }.take(6) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "State",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF475569)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(8.dp))
                                        .background(Color.White, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (state.isEmpty()) {
                                        Text("State", fontSize = 14.sp, color = Color(0xFF94A3B8))
                                    }
                                    BasicTextField(
                                        value = state,
                                        onValueChange = { state = it },
                                        textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val isFormValid = name.isNotBlank()
            val buttonLabel = when {
                existingCustomer != null -> "SAVE CHANGES"
                partyType.equals("Supplier", ignoreCase = true) -> "ADD SUPPLIER"
                else -> "ADD CUSTOMER"
            }

            Button(
                onClick = {
                    if (isFormValid && !isUploadingAndSaving) {
                        val balance = openingBalance.toDoubleOrNull() ?: 0.0
                        val formattedPhone = if (phone.isNotBlank() && !phone.startsWith("+")) {
                            "+91$phone"
                        } else {
                            phone
                        }

                        coroutineScope.launch {
                            isUploadingAndSaving = true
                            val pendingFile = localPhotoFile
                            val resolvedPhotoUrl: String? = if (pendingFile != null && pendingFile.exists()) {
                                val bytes = withContext(Dispatchers.IO) {
                                    try {
                                        pendingFile.readBytes()
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                                val uploaded = if (bytes != null && onUploadPhoto != null) {
                                    onUploadPhoto(bytes, "jpg")
                                } else {
                                    null
                                }
                                if (uploaded.isNullOrBlank()) {
                                    isUploadingAndSaving = false
                                    Toast.makeText(
                                        context,
                                        "Failed to upload profile photo. Check connection and try again.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@launch
                                }
                                pendingFile.delete()
                                localPhotoFile = null
                                uploaded
                            } else {
                                ImageUtils.resolveCustomerPhotoUrlOrDefault(photoUrl)
                            }

                            onConfirm(
                                name.trim(),
                                formattedPhone.trim(),
                                email.trim(),
                                balance,
                                balanceType,
                                partyType,
                                resolvedPhotoUrl,
                                gst.trim().ifBlank { null }
                            )
                            isUploadingAndSaving = false
                            sheetState.hide()
                            onDismiss()
                        }
                    }
                },
                enabled = isFormValid && !isUploadingAndSaving,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandBlue,
                    disabledContainerColor = Color(0xFF94A3B8),
                    contentColor = Color.White,
                    disabledContentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isUploadingAndSaving) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "UPLOADING & SAVING...",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = Color.White
                        )
                    }
                } else {
                    Text(
                        text = buttonLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

    if (showPhotoOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoOptionsDialog = false },
            title = {
                Text("Party Photo", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showPhotoOptionsDialog = false
                                galleryLauncher.launch("image/*")
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = BrandBlue)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Choose from Gallery", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showPhotoOptionsDialog = false
                                pastedUrlInput = photoUrl?.takeUnless {
                                    it == com.sumanonline.hisabkhata.core.common.Constants.DEFAULT_CUSTOMER_PHOTO_URL
                                } ?: ""
                                showPasteUrlDialog = true
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = BrandBlue)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Paste Image URL", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }

                    if (localPhotoFile != null || !photoUrl.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    localPhotoFile?.delete()
                                    localPhotoFile = null
                                    photoUrl = null
                                    showPhotoOptionsDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = GiveRed)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Remove Photo", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = GiveRed)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoOptionsDialog = false }) {
                    Text("Cancel", color = Color(0xFF64748B))
                }
            }
        )
    }

    if (showPasteUrlDialog) {
        AlertDialog(
            onDismissRequest = { showPasteUrlDialog = false },
            title = {
                Text("Paste Image URL", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column {
                    Text("Enter direct web link to profile image (https://...):", fontSize = 13.sp, color = Color(0xFF64748B))
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pastedUrlInput,
                        onValueChange = { pastedUrlInput = it },
                        placeholder = { Text("https://example.com/photo.jpg") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = pastedUrlInput.trim()
                        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                            localPhotoFile?.delete()
                            localPhotoFile = null
                            photoUrl = trimmed
                            pastedUrlInput = ""
                            showPasteUrlDialog = false
                        } else {
                            Toast.makeText(
                                context,
                                "Please enter a valid http/https image URL",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteUrlDialog = false }) {
                    Text("Cancel", color = Color(0xFF64748B))
                }
            }
        )
    }
}
