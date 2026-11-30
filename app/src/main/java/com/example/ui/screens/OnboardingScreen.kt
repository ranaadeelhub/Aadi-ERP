package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Spacer(modifier = Modifier.height(16.dp))

            when (step) {
                0 -> {
                    Image(
                        painter = painterResource(id = R.drawable.img_family_hero_1796035042673),
                        contentDescription = strings.welcomeTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = strings.welcomeTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.welcomeSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(strings.chooseLanguage, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = currentLanguage == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text("English") },
                            leadingIcon = if (currentLanguage == AppLanguage.EN) {
                                { Icon(Icons.Filled.Check, null) }
                            } else null,
                            modifier = Modifier.testTag("lang_en_chip")
                        )
                        FilterChip(
                            selected = currentLanguage == AppLanguage.UR,
                            onClick = { onLanguageChange(AppLanguage.UR) },
                            label = { Text("اردو (RTL)") },
                            leadingIcon = if (currentLanguage == AppLanguage.UR) {
                                { Icon(Icons.Filled.Check, null) }
                            } else null,
                            modifier = Modifier.testTag("lang_ur_chip")
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(strings.chooseCurrency, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SupportedCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = selectedCurrency == cur.code,
                                onClick = { selectedCurrency = cur.code },
                                label = { Text("${cur.code} (${cur.symbol})") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it },
                        label = { Text(strings.yourNameOptional) },
                        placeholder = { Text(strings.nameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                    )
                }

                1 -> {
                    Text(
                        text = strings.firstAccountTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it },
                        label = { Text(strings.accountNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_account_name")
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(strings.accountTypeLabel, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AccountType.entries.forEach { t ->
                            FilterChip(
                                selected = accountType == t,
                                onClick = {
                                    accountType = t
                                    accountName = if (currentLanguage.isUrdu) t.labelUr else t.labelEn
                                },
                                label = { Text(if (currentLanguage.isUrdu) t.labelUr else t.labelEn) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = openingBalanceText,
                        onValueChange = { openingBalanceText = it },
                        label = { Text("${strings.openingBalanceLabel} ($selectedCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_opening_balance")
                    )
                }

                else -> {
                    Text(
                        text = strings.familyMembersOptional,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.addMemberPrompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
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
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newMemberRel,
                            onValueChange = { newMemberRel = it },
                            label = { Text(strings.relationshipLabel) },
                            singleLine = true,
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
                    Spacer(modifier = Modifier.height(12.dp))
                    members.forEachIndexed { index, pair ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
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

            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OutlinedButton(onClick = { step-- }) {
                        Text(strings.back)
                    }
                } else {
                    TextButton(
                        onClick = {
                            onComplete(currentLanguage, selectedCurrency, userName, null, AccountType.CASH, 0L, emptyList())
                        },
                        modifier = Modifier.testTag("onboarding_skip_all")
                    ) {
                        Text(strings.skip)
                    }
                }

                if (step < 2) {
                    Button(
                        onClick = { step++ },
                        modifier = Modifier.testTag("onboarding_next_button")
                    ) {
                        Text(strings.next)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val bal = MoneyFormat.parseToMinor(openingBalanceText) ?: 0L
                                onComplete(currentLanguage, selectedCurrency, userName, accountName.takeIf { it.isNotBlank() }, accountType, bal, emptyList())
                            }
                        ) {
                            Text(strings.skip)
                        }
                        Button(
                            onClick = {
                                val bal = MoneyFormat.parseToMinor(openingBalanceText) ?: 0L
                                onComplete(currentLanguage, selectedCurrency, userName, accountName.takeIf { it.isNotBlank() }, accountType, bal, members.toList())
                            },
                            modifier = Modifier.testTag("onboarding_finish_button")
                        ) {
                            Text(strings.finishSetup)
                        }
                    }
                }
            }
        }
    }
}
