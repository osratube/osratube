package com.osratube.ui.screens.onboarding

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.util.LocaleHelper
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.security.PinManager
import com.osratube.ui.screens.parent.dialogs.LanguageSelectionDialog
import com.osratube.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import java.util.UUID

@Composable
fun OnboardingFlow(
    channelDao: ChannelDao,
    pinManager: PinManager,
    onboardingManager: OnboardingManager,
    onFinished: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var step by rememberSaveable { mutableStateOf(1) } // 1 إلى 5
    var showLanguageDialog by remember { mutableStateOf(false) }

    var tempPin by rememberSaveable { mutableStateOf("") }
    var tempConfirmPin by rememberSaveable { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var childName by rememberSaveable { mutableStateOf("") }
    var createdChildId by rememberSaveable { mutableStateOf("") }
    var childCreated by rememberSaveable { mutableStateOf(false) }
    var isCreatingChild by rememberSaveable { mutableStateOf(false) }

    var channelInput by rememberSaveable { mutableStateOf("") }

    Scaffold(containerColor = BgCream) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (step) {
                // -----------------------------------------------------------------
                // الخطوة 1: شاشة الترحيب واختيار اللغة (تفتح نافذة اللغات المتاحة)
                // -----------------------------------------------------------------
                1 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .clip(CircleShape)
                                .background(TealLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_child),
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(56.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = stringResource(id = R.string.welcome_title),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = stringResource(id = R.string.onboarding_welcome_tagline),
                            fontSize = 16.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 24.sp
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        // زر فتح نافذة اختيار اللغة المنسدلة
                        OutlinedButton(
                            onClick = { showLanguageDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, TealPrimary)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_language),
                                contentDescription = null,
                                tint = TealPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = LocaleHelper.getCurrentLanguageDisplayName(),
                                color = TealPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = { step = 2 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            Text(
                                text = stringResource(id = R.string.onboarding_start),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                    }
                }

                // -----------------------------------------------------------------
                // الخطوة 2: إنشاء الرقم السري للأب وتأكيده
                // -----------------------------------------------------------------
                2 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(id = R.string.onboarding_pin_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.onboarding_pin_subtitle),
                            fontSize = 14.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        OutlinedTextField(
                            value = tempPin,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) tempPin = it },
                            placeholder = { Text("•••• (PIN)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = tempConfirmPin,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) tempConfirmPin = it },
                            placeholder = { Text(stringResource(id = R.string.onboarding_pin_confirm)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (pinError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = pinError!!, color = ErrorRed, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = {
                                if (tempPin.length == 4 && tempPin == tempConfirmPin) {
                                    pinManager.setPin(tempPin)
                                    step = 3
                                } else {
                                    pinError = context.getString(R.string.onboarding_pin_mismatch)
                                }
                            },
                            enabled = tempPin.length == 4 && tempConfirmPin.length == 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            Text(
                                text = stringResource(id = R.string.btn_next),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                    }
                }

                // -----------------------------------------------------------------
                // الخطوة 3: إضافة أول طفل
                // -----------------------------------------------------------------
                3 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(id = R.string.onboarding_child_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        OutlinedTextField(
                            value = childName,
                            onValueChange = { childName = it },
                            placeholder = { Text(stringResource(id = R.string.onboarding_child_name_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        Button(
                            onClick = {
                                when {
                                    isCreatingChild -> Unit
                                    childCreated -> step = 4
                                    childName.isNotBlank() -> {
                                        isCreatingChild = true
                                        val newId = UUID.randomUUID().toString()
                                        createdChildId = newId
                                        scope.launch(Dispatchers.IO) {
                                            val profile = ChildProfile(id = newId, name = childName.trim(), dailyLimitMinutes = 0)
                                            channelDao.insertProfile(profile)
                                            onboardingManager.setCompleted(true)
                                            withContext(Dispatchers.Main) {
                                                childCreated = true
                                                isCreatingChild = false
                                                step = 4
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = childName.isNotBlank() && !isCreatingChild,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                        ) {
                            Text(
                                text = stringResource(id = R.string.btn_next),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                    }
                }

                // -----------------------------------------------------------------
                // الخطوة 4: اعتماد أول قناة
                // -----------------------------------------------------------------
                4 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(id = R.string.onboarding_channel_title),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.onboarding_channel_subtitle),
                            fontSize = 14.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        com.osratube.data.preset.PresetChannels.list.forEach { preset ->
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val info = ChannelInfo.getInfo(ServiceList.YouTube, preset.url)
                                                channelDao.insertChannel(
                                                    AllowedChannel(
                                                        profileId = createdChildId,
                                                        channelId = info.id ?: info.name,
                                                        channelName = info.name,
                                                        channelUrl = preset.url,
                                                        thumbnailUrl = info.avatars.firstOrNull()?.url ?: "",
                                                        channelKey = resolveChannelKey(
                                                            channelId = info.id,
                                                            channelUrl = preset.url
                                                        )
                                                    )
                                                )
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, "تمت إضافة ${preset.name} بنجاح", Toast.LENGTH_SHORT).show()
                                                    step = 5
                                                }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, "تعذر إضافة القناة", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = BgWhite)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.name, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(preset.description, fontSize = 12.sp, color = TextMuted)
                                    }
                                    Text("+ اعتماد", color = TealPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = channelInput,
                            onValueChange = { channelInput = it },
                            placeholder = { Text("أو اكتب رابط القناة / المعرف @") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { step = 5 },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(26.dp)
                            ) {
                                Text(stringResource(id = R.string.btn_skip), color = TextSecondary)
                            }

                            Button(
                                onClick = {
                                    if (channelInput.isNotBlank()) {
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val fullUrl = if (channelInput.startsWith("http")) channelInput else "https://www.youtube.com/${channelInput.trim()}"
                                                val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)
                                                channelDao.insertChannel(
                                                    AllowedChannel(
                                                        profileId = createdChildId,
                                                        channelId = info.id ?: info.name,
                                                        channelName = info.name,
                                                        channelUrl = fullUrl,
                                                        thumbnailUrl = info.avatars.firstOrNull()?.url ?: "",
                                                        channelKey = resolveChannelKey(
                                                            channelId = info.id,
                                                            channelUrl = fullUrl
                                                        )
                                                    )
                                                )
                                                withContext(Dispatchers.Main) {
                                                    step = 5
                                                }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, "تعذر جلب القناة", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(26.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                            ) {
                                Text(stringResource(id = R.string.btn_next), color = TextWhite)
                            }
                        }
                    }
                }

                // -----------------------------------------------------------------
                // الخطوة 5: شاشة النجاح والانطلاق
                // -----------------------------------------------------------------
                5 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("🎉", fontSize = 70.sp)
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = stringResource(id = R.string.onboarding_success_title),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(40.dp))

                        Button(
                            onClick = {
                                onboardingManager.setCompleted(true)
                                onFinished(createdChildId)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CoralAccent)
                        ) {
                            Text(
                                text = stringResource(id = R.string.onboarding_success_btn),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        LanguageSelectionDialog(
            onDismiss = { showLanguageDialog = false }
        )
    }
}
