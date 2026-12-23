package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.AccountType
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.AnimatedGlassProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.util.MoneyFormat
import com.example.util.SupportedCurrency

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onComplete: (
        language: AppLanguage,
        currency: String,
        userName: String,
        firstAccountName: String?,
        firstAccountType: AccountType,
        openingBalanceMinor: Long,
        members: List<Pair<String, String>>,
    ) -> Unit,
) {
    val strings = LocalAppStrings.current
    var step by remember { mutableIntStateOf(0) }
    var selectedCurrency by remember { mutableStateOf("PKR") }
    var userName by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("Cash") }
    var accountType by remember { mutableStateOf(AccountType.CASH) }
    var openingBalanceText by remember { mutableStateOf("0") }
    var newMemberName by remember { mutableStateOf("") }
    var newMemberRel by remember { mutableStateOf("") }
    val members = remember { mutableStateListOf<Pair<String, String>>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            AnimatedGlassProgressBar(
                progress = (step + 1) / 3f,
                height = 8.dp
            )
            Spacer(modifier = Modifier.height(16.dp))

            when (step) {
                0 -> {
                    Image(
                        painter = painterResource(id = R.drawable.img_batvio_hero_1798033759321),
                        contentDescription = strings.welcomeTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    GlassCard(cornerRadius = 24.dp, contentPadding = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "BATVIO",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Your Money, Clearly.",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = strings.welcomeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.welcomeSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(strings.chooseLanguage, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassPillChip(
                                    label = "English",
                                    selected = currentLanguage == AppLanguage.EN,
                                    onClick = { onLanguageChange(AppLanguage.EN) },
                                    modifier = Modifier.testTag("lang_en_chip")
                                )
                                GlassPillChip(
                                    label = "اردو (RTL)",
                                    selected = currentLanguage == AppLanguage.UR,
                                    onClick = { onLanguageChange(AppLanguage.UR) },
                                    modifier = Modifier.testTag("lang_ur_chip")
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(strings.chooseCurrency, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SupportedCurrency.entries.forEach { cur ->
                                    GlassPillChip(
                                        label = "${cur.code} (${cur.symbol})",
                                        selected = selectedCurrency == cur.code,
                                        onClick = { selectedCurrency = cur.code }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = userName,
                                onValueChange = { userName = it },
                                label = { Text(strings.yourNameOptional) },
                                placeholder = { Text(strings.nameHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                            )
                        }
                    }
                }

                1 -> {
                    GlassCard(cornerRadius = 24.dp, contentPadding = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = strings.firstAccountTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = accountName,
                                onValueChange = { accountName = it },
                                label = { Text(strings.accountNameLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_account_name")
                            )
                            Text(strings.accountTypeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AccountType.entries.forEach { t ->
                                    GlassPillChip(
                                        label = if (currentLanguage.isUrdu) t.labelUr else t.labelEn,
                                        selected = accountType == t,
                                        onClick = {
                                            accountType = t
                                            accountName = if (currentLanguage.isUrdu) t.labelUr else t.labelEn
                                        }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = openingBalanceText,
                                onValueChange = { openingBalanceText = it },
                                label = { Text("${strings.openingBalanceLabel} ($selectedCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_opening_balance")
                            )
                        }
                    }
                }

                else -> {
                    GlassCard(cornerRadius = 24.dp, contentPadding = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = strings.familyMembersOptional,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.addMemberPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newMemberName,
                                    onValueChange = { newMemberName = it },
                                    label = { Text(strings.memberNameLabel) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newMemberRel,
                                    onValueChange = { newMemberRel = it },
                                    label = { Text(strings.relationshipLabel) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (newMemberName.isNotBlank()) {
                                            members.add(newMemberName.trim() to newMemberRel.trim())
                                            newMemberName = ""
                                            newMemberRel = ""
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = strings.addFamilyMember)
                                }
                            }
                            members.forEachIndexed { index, pair ->
                                GlassCard(cornerRadius = 14.dp, secondary = true, contentPadding = 10.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${pair.first} (${pair.second.ifBlank { "Family" }})")
                                        IconButton(onClick = { members.removeAt(index) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.back)
                    }
                } else {
                    TextButton(
                        onClick = {
                            onComplete(currentLanguage, selectedCurrency, userName, null, AccountType.CASH, 0L, emptyList())
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_skip_all")
                    ) {
                        Text(strings.skip)
                    }
                }

                if (step < 2) {
                    Button(
                        onClick = { step++ },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_next_button")
                    ) {
                        Text(strings.next)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val bal = MoneyFormat.parseToMinor(openingBalanceText) ?: 0L
                                onComplete(currentLanguage, selectedCurrency, userName, accountName.takeIf { it.isNotBlank() }, accountType, bal, emptyList())
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.skip)
                        }
                        Button(
                            onClick = {
                                val bal = MoneyFormat.parseToMinor(openingBalanceText) ?: 0L
                                onComplete(currentLanguage, selectedCurrency, userName, accountName.takeIf { it.isNotBlank() }, accountType, bal, members.toList())
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_finish_button")
                        ) {
                            Text(strings.finishSetup)
                        }
                    }
                }
            }
        }
    }
}
