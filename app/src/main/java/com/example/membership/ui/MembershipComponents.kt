package com.example.membership.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.membership.MembershipStatus
import com.example.membership.PaymentRequestStatus
import com.example.ui.theme.LocalFinanceColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatPkr(amount: Long): String {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    return "PKR ${nf.format(amount)}"
}

fun formatMembershipDate(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
}

fun formatMembershipDateShort(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

@Composable
fun MembershipStatusBadge(
    status: MembershipStatus,
    lifetime: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    val (bg, fg, icon, text) = when {
        status == MembershipStatus.PREMIUM && lifetime -> Quad(
            Color(0xFF0F766E).copy(alpha = 0.14f),
            Color(0xFF0F766E),
            Icons.Filled.CheckCircle,
            "Lifetime Premium",
        )
        status == MembershipStatus.TRIAL -> Quad(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Filled.HourglassTop,
            status.label,
        )
        status == MembershipStatus.PREMIUM -> Quad(
            fin.income.copy(alpha = 0.14f),
            fin.income,
            Icons.Filled.CheckCircle,
            status.label,
        )
        status == MembershipStatus.PENDING -> Quad(
            Color(0xFFD97706).copy(alpha = 0.15f),
            Color(0xFFB45309),
            Icons.Filled.HourglassTop,
            status.label,
        )
        status == MembershipStatus.EXPIRED || status == MembershipStatus.REJECTED -> Quad(
            fin.expense.copy(alpha = 0.13f),
            fin.expense,
            Icons.Filled.Warning,
            status.label,
        )
        status == MembershipStatus.SUSPENDED -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.Lock,
            status.label,
        )
        else -> Quad(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.primary,
            Icons.Filled.Person,
            status.label,
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun RequestStatusBadge(status: PaymentRequestStatus) {
    val fin = LocalFinanceColors.current
    val (bg, fg) = when (status) {
        PaymentRequestStatus.APPROVED -> fin.income.copy(alpha = 0.14f) to fin.income
        PaymentRequestStatus.REJECTED -> fin.expense.copy(alpha = 0.14f) to fin.expense
        PaymentRequestStatus.PENDING -> Color(0xFFD97706).copy(alpha = 0.14f) to Color(0xFFB45309)
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun DistributionBarRow(
    label: String,
    count: Int,
    total: Int,
    color: Color,
) {
    val fraction = if (total <= 0) 0f else (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$count", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
