package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Boy
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Face2
import androidx.compose.material.icons.filled.Face3
import androidx.compose.material.icons.filled.Face4
import androidx.compose.material.icons.filled.Face5
import androidx.compose.material.icons.filled.Face6
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Girl
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Man
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Woman
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.FamilyMemberEntity

enum class FamilyRelationType(
    val labelEn: String,
    val labelUr: String,
    val icon: ImageVector,
    val gradientStart: Color,
    val gradientEnd: Color,
    val keywords: List<String>,
) {
    FATHER(
        labelEn = "Father",
        labelUr = "والد",
        icon = Icons.Filled.Man,
        gradientStart = Color(0xFF1D4ED8),
        gradientEnd = Color(0xFF0E2A75),
        keywords = listOf("father", "dad", "papa", "baba", "abu", "abbu", "والد", "ابو", "بابا"),
    ),
    MOTHER(
        labelEn = "Mother",
        labelUr = "والدہ",
        icon = Icons.Filled.Woman,
        gradientStart = Color(0xFF0284C7),
        gradientEnd = Color(0xFF1E40AF),
        keywords = listOf("mother", "mom", "mama", "ami", "ammi", "walida", "والدہ", "امی", "ماں"),
    ),
    BROTHER(
        labelEn = "Brother",
        labelUr = "بھائی",
        icon = Icons.Filled.Face6,
        gradientStart = Color(0xFF2563EB),
        gradientEnd = Color(0xFF4F46E5),
        keywords = listOf("brother", "bro", "bhai", "بھائی"),
    ),
    SISTER(
        labelEn = "Sister",
        labelUr = "بہن",
        icon = Icons.Filled.Face3,
        gradientStart = Color(0xFF0891B2),
        gradientEnd = Color(0xFF2563EB),
        keywords = listOf("sister", "sis", "behn", "baji", "aapi", "api", "بہن", "باجی"),
    ),
    HUSBAND(
        labelEn = "Husband",
        labelUr = "شوہر",
        icon = Icons.Filled.Favorite,
        gradientStart = Color(0xFF1E40AF),
        gradientEnd = Color(0xFF3730A3),
        keywords = listOf("husband", "spouse", "shohar", "mian", "شوہر", "میاں"),
    ),
    WIFE(
        labelEn = "Wife",
        labelUr = "بیوی",
        icon = Icons.Filled.Face4,
        gradientStart = Color(0xFF0EA5E9),
        gradientEnd = Color(0xFF1D4ED8),
        keywords = listOf("wife", "biwi", "begum", "بیوی", "بیگم"),
    ),
    SON(
        labelEn = "Son",
        labelUr = "بیٹا",
        icon = Icons.Filled.Boy,
        gradientStart = Color(0xFF0369A1),
        gradientEnd = Color(0xFF0284C7),
        keywords = listOf("son", "beta", "boy", "بیٹا"),
    ),
    DAUGHTER(
        labelEn = "Daughter",
        labelUr = "بیٹی",
        icon = Icons.Filled.Girl,
        gradientStart = Color(0xFF3B82F6),
        gradientEnd = Color(0xFF06B6D4),
        keywords = listOf("daughter", "beti", "girl", "بیٹی"),
    ),
    OTHER(
        labelEn = "Other Family Member",
        labelUr = "دیگر فرد",
        icon = Icons.Filled.Groups,
        gradientStart = Color(0xFF334155),
        gradientEnd = Color(0xFF1E3A8A),
        keywords = listOf("family", "other", "relative", "uncle", "aunt", "cousin", "grandfather", "grandmother", "دیگر", "خاندان"),
    );

    companion object {
        fun fromRelationship(raw: String?): FamilyRelationType {
            val clean = raw.orEmpty().trim().lowercase()
            if (clean.isEmpty()) return OTHER
            return entries.firstOrNull { type ->
                type.keywords.any { kw -> clean.contains(kw) }
            } ?: OTHER
        }
    }
}

@Composable
fun FamilyMemberAvatar(
    member: FamilyMemberEntity,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier,
) {
    val relation = FamilyRelationType.fromRelationship(member.relationship)
    val iconSize = (size.value * 0.52f).dp
    val borderColor = Color.White.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .size(size)
            .shadow(6.dp, CircleShape, ambientColor = relation.gradientStart.copy(alpha = 0.25f))
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(relation.gradientStart, relation.gradientEnd)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!member.photoUri.isNullOrBlank()) {
            AsyncImage(
                model = member.photoUri,
                contentDescription = "${member.name} (${member.relationship})",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = relation.icon,
                    contentDescription = "${member.name} (${if (member.relationship.isNotBlank()) member.relationship else relation.labelEn})",
                    tint = Color.White,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
        // Subtle crisp white outer ring
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, borderColor)
        ) {}
    }
}

@Composable
fun FamilyRelationshipPicker(
    selectedRelationship: String,
    isUrdu: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeType = FamilyRelationType.fromRelationship(selectedRelationship)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FamilyRelationType.entries.forEach { rel ->
            val label = if (isUrdu) rel.labelUr else rel.labelEn
            val selected = selectedRelationship.isNotBlank() && activeType == rel
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(if (isUrdu) rel.labelUr else rel.labelEn) }
                    .testTag("family_rel_chip_${rel.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = rel.icon,
                        contentDescription = label,
                        tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
