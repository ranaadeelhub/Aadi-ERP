package com.example.business.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.business.storage.ReceiptImageStorage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun businessCategoryIcon(iconKey: String, name: String = ""): ImageVector {
    val key = iconKey.trim().lowercase()
    val nm = name.trim().lowercase()
    return when {
        key == "home" || nm.contains("rent") || nm.contains("کرایہ") -> Icons.Outlined.HomeWork
        key == "bolt" || nm.contains("electric") || nm.contains("بجلی") -> Icons.Outlined.Bolt
        key == "salaries" || nm.contains("salar") || nm.contains("تنخوا") -> Icons.Outlined.Badge
        key == "transport" || nm.contains("transport") || nm.contains("ٹرانسپورٹ") -> Icons.Outlined.LocalShipping
        key == "food" || nm.contains("food") || nm.contains("کھانا") -> Icons.Outlined.Restaurant
        key == "maintenance" || nm.contains("maint") || nm.contains("repair") || nm.contains("مرمت") -> Icons.Outlined.Build
        key == "shopping" || nm.contains("shop") || nm.contains("خریداری") -> Icons.Outlined.ShoppingBag
        key == "utilities" || nm.contains("util") || nm.contains("water") || nm.contains("gas") -> Icons.Outlined.WaterDrop
        key == "packaging" || nm.contains("pack") || nm.contains("box") -> Icons.Outlined.Inventory2
        key == "commission" || key == "service" || key == "scrap" -> Icons.Outlined.AttachMoney
        key == "other" || nm.contains("other") || nm.contains("دیگر") -> Icons.AutoMirrored.Outlined.ReceiptLong
        else -> Icons.Outlined.Category
    }
}

@Composable
fun ReceiptAttachmentSection(
    receiptUri: String?,
    onReceiptChanged: (String?) -> Unit,
    onViewFullScreen: (String) -> Unit,
    isUrdu: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = withContext(Dispatchers.IO) {
                    ReceiptImageStorage.persistImageFromUri(context, uri.toString())
                }
                onReceiptChanged(persisted)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null && file.exists() && file.length() > 0L) {
            scope.launch {
                val persisted = withContext(Dispatchers.IO) {
                    ReceiptImageStorage.persistCapturedPhoto(context, file)
                }
                onReceiptChanged(persisted)
            }
        } else if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun launchCamera() {
        runCatching {
            val (file, contentUri) = ReceiptImageStorage.createTempCameraFileAndUri(context)
            pendingCameraFile = file
            cameraLauncher.launch(contentUri)
        }.onFailure {
            pendingCameraFile = null
            Toast.makeText(
                context,
                if (isUrdu) "کیمرہ دستیاب نہیں ہے" else "Camera unavailable on this device",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isUrdu) "رسید / بل کی تصویر (اختیاری)" else "Receipt / Invoice Photo (Optional)",
            style = MaterialTheme.typography.labelLarge
        )

        if (!receiptUri.isNullOrBlank()) {
            val imageModel = remember(receiptUri) {
                ReceiptImageStorage.resolveLocalFile(receiptUri) ?: Uri.parse(receiptUri)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onViewFullScreen(receiptUri) }
                            .testTag("receipt_thumbnail_preview")
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(imageModel)
                                .crossfade(true)
                                .build(),
                            contentDescription = if (isUrdu) "منسلک رسید دیکھیں" else "View attached receipt",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(3.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isUrdu) "رسید منسلک ہے" else "Receipt Attached",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isUrdu) "پوری تصویر دیکھنے کے لیے ٹیپ کریں" else "Tap thumbnail to inspect full size",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { onReceiptChanged(null) },
                        modifier = Modifier.testTag("receipt_remove_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = if (isUrdu) "رسید ہٹائیں" else "Remove receipt",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { launchCamera() },
                modifier = Modifier
                    .weight(1f)
                    .testTag("receipt_camera_button")
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (receiptUri != null) {
                        if (isUrdu) "نئی تصویر" else "Retake Photo"
                    } else {
                        if (isUrdu) "کیمرہ" else "Camera"
                    }
                )
            }
            OutlinedButton(
                onClick = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("receipt_gallery_button")
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (receiptUri != null) {
                        if (isUrdu) "تبدیل کریں" else "Replace"
                    } else {
                        if (isUrdu) "گیلری" else "Gallery"
                    }
                )
            }
        }
    }
}

@Composable
fun ReceiptThumbnailBadge(
    receiptUri: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val context = LocalContext.current
    val imageModel = remember(receiptUri) {
        ReceiptImageStorage.resolveLocalFile(receiptUri) ?: Uri.parse(receiptUri)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .size(size)
            .testTag("receipt_card_thumbnail")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageModel)
                    .crossfade(true)
                    .build(),
                contentDescription = "Receipt thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(1.dp)
            ) {
                Icon(
                    Icons.Outlined.ZoomIn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
fun FullScreenReceiptDialog(
    receiptUri: String,
    isUrdu: Boolean = false,
    onDismiss: () -> Unit,
    onReplace: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val imageModel = remember(receiptUri) {
        ReceiptImageStorage.resolveLocalFile(receiptUri) ?: Uri.parse(receiptUri)
    }
    var scale by remember(receiptUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(receiptUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(receiptUri) { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0A0D14),
            modifier = Modifier
                .fillMaxSize()
                .testTag("full_screen_receipt_dialog")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageModel)
                        .crossfade(true)
                        .build(),
                    contentDescription = if (isUrdu) "پوری رسید" else "Full-size receipt image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(receiptUri) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                if (nextScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUrdu) "رسید کا معائنہ (زوم کریں)" else "Receipt Preview (Pinch to zoom)",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("receipt_viewer_close")
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = if (isUrdu) "بند کریں" else "Close",
                            tint = Color.White
                        )
                    }
                }

                if (onReplace != null || onRemove != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (onReplace != null) {
                            OutlinedButton(
                                onClick = onReplace,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isUrdu) "تبدیل کریں" else "Replace", color = Color.White)
                            }
                        }
                        if (onRemove != null) {
                            Button(
                                onClick = onRemove,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isUrdu) "ہٹائیں" else "Remove")
                            }
                        }
                    }
                }
            }
        }
    }
}
