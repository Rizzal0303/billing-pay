package com.example.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.StaffEntity
import com.example.ui.components.CrispBackdrop
import com.example.ui.theme.*

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoginSuccess: (StaffEntity) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current
    val isDark = isAppDarkTheme()
    val crispColors = FintechCrispTheme.colors
    val scrollState = rememberScrollState()
    val pinFocusRequester = remember { FocusRequester() }

    val cardShape = RoundedCornerShape(22.dp)
    val cardBorderStroke = if (crispColors.isGlassStyle) {
        BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    crispColors.specularBorderTop,
                    crispColors.specularBorderMid,
                    crispColors.specularBorderBottom
                )
            )
        )
    } else {
        BorderStroke(
            1.dp,
            if (isDark) crispColors.specularBorderTop else crispColors.borderColor
        )
    }
    val cardShadowElevation = if (crispColors.cardElevation > 0.dp) {
        16.dp
    } else if (isDark) {
        16.dp
    } else {
        12.dp
    }

    CrispBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(crispColors.ambientGlowPrimary, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.12f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.12f),
                    radius = size.width * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(crispColors.ambientGlowSecondary, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.88f),
                        radius = size.width * 0.68f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.88f),
                    radius = size.width * 0.68f
                )
                drawCircle(
                    color = crispColors.accentContent.copy(alpha = if (isDark) 0.08f else 0.05f),
                    radius = size.width * 0.48f,
                    center = Offset(size.width * 0.96f, size.height * 0.08f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = cardShape,
                    color = crispColors.cardFill,
                    border = cardBorderStroke,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .shadow(
                            elevation = cardShadowElevation,
                            shape = cardShape,
                            ambientColor = crispColors.shadowColor,
                            spotColor = crispColors.shadowColor
                        )
                        .testTag("login_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Theme-aware Integrated Hero Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(crispColors.heroBrush)
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                crispColors.heroDotColor.copy(alpha = 0.24f),
                                                crispColors.secondaryAccent.copy(alpha = 0.08f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.90f, size.height * 0.18f),
                                            radius = size.width * 0.52f
                                        ),
                                        center = Offset(size.width * 0.90f, size.height * 0.18f),
                                        radius = size.width * 0.52f
                                    )
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.07f),
                                        radius = size.width * 0.34f,
                                        center = Offset(size.width * 0.94f, size.height * 0.14f),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(crispColors.heroAccentBrush)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 18.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(crispColors.heroDotColor)
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = "KASIR POS & PENAGIHAN",
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.95.sp
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = crispColors.heroPillBg,
                                        border = BorderStroke(0.8.dp, crispColors.heroPillText.copy(alpha = 0.38f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VerifiedUser,
                                                contentDescription = null,
                                                tint = crispColors.heroPillText,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Akses Petugas",
                                                color = crispColors.heroPillText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .border(
                                                BorderStroke(1.2.dp, crispColors.heroPillText.copy(alpha = 0.44f)),
                                                RoundedCornerShape(15.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.netplus_icon_custom),
                                            contentDescription = "Logo Netplus",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Netplus",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            fontSize = 23.sp,
                                            letterSpacing = (-0.5).sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Kelola tagihan WiFi cepat & akurat",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = crispColors.heroBorderColor.copy(alpha = 0.45f)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 20.dp)
                        ) {
                            Text(
                                text = "Masuk Akun",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 19.sp
                            )
                            Text(
                                text = "Masukkan username dan PIN otorisasi Anda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            AnimatedVisibility(
                                visible = uiState.errorMessage != null,
                                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                                exit = fadeOut(tween(140)) + shrinkVertically(tween(150))
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 14.dp)
                                        .testTag("login_error_message"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) DangerRed.copy(alpha = 0.18f) else DangerRedLight,
                                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.40f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (isDark) FintechRose80 else DangerRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = uiState.errorMessage ?: "",
                                            color = if (isDark) FintechRose80 else DangerRedDark,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            val accentPrimary = MaterialTheme.colorScheme.primary
                            val unfocusedFieldBg = crispColors.containerFill.copy(
                                alpha = if (crispColors.isGlassStyle) 0.55f else if (isDark) 0.65f else 0.50f
                            )
                            val focusedFieldBg = MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (isDark) 0.25f else 0.32f
                            )
                            val unfocusedFieldBorder = crispColors.borderColor
                            val iconBadgeBg = accentPrimary.copy(alpha = if (isDark) 0.16f else 0.10f)

                            OutlinedTextField(
                                value = uiState.username,
                                onValueChange = { viewModel.onUsernameChanged(it) },
                                label = { Text("Username", fontWeight = FontWeight.SemiBold) },
                                placeholder = {
                                    Text(
                                        text = "Masukkan username petugas",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(iconBadgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PersonOutline,
                                            contentDescription = null,
                                            tint = accentPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_username_input"),
                                shape = RoundedCornerShape(13.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentPrimary,
                                    unfocusedBorderColor = unfocusedFieldBorder,
                                    focusedLabelColor = accentPrimary,
                                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    focusedContainerColor = focusedFieldBg,
                                    unfocusedContainerColor = unfocusedFieldBg,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    cursorColor = accentPrimary
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        pinFocusRequester.requestFocus()
                                    }
                                )
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = uiState.pin,
                                onValueChange = { viewModel.onPinChanged(it) },
                                label = { Text("PIN Otorisasi", fontWeight = FontWeight.SemiBold) },
                                placeholder = {
                                    Text(
                                        text = "4–6 digit PIN",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(iconBadgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LockOpen,
                                            contentDescription = null,
                                            tint = accentPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { viewModel.togglePinVisibility() },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Tampilkan atau sembunyikan PIN",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                visualTransformation = if (uiState.isPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(pinFocusRequester)
                                    .testTag("login_pin_input"),
                                shape = RoundedCornerShape(13.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentPrimary,
                                    unfocusedBorderColor = unfocusedFieldBorder,
                                    focusedLabelColor = accentPrimary,
                                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    focusedContainerColor = focusedFieldBg,
                                    unfocusedContainerColor = unfocusedFieldBg,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    cursorColor = accentPrimary
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        viewModel.login(onLoginSuccess)
                                    }
                                )
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            val submitInteractionSource = remember { MutableInteractionSource() }
                            val isSubmitPressed by submitInteractionSource.collectIsPressedAsState()
                            val submitScale by animateFloatAsState(
                                targetValue = if (isSubmitPressed && !uiState.isLoading) 0.982f else 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f),
                                label = "loginSubmitPressScale"
                            )
                            val buttonShape = RoundedCornerShape(13.dp)
                            val buttonContentColor = crispColors.primaryButtonText

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .scale(submitScale)
                                    .clip(buttonShape)
                                    .background(
                                        brush = crispColors.primaryButtonBrush,
                                        alpha = if (uiState.isLoading) 0.72f else 1f
                                    )
                                    .clickable(
                                        enabled = !uiState.isLoading,
                                        role = Role.Button,
                                        interactionSource = submitInteractionSource,
                                        indication = ripple(color = buttonContentColor.copy(alpha = 0.20f)),
                                        onClick = {
                                            focusManager.clearFocus()
                                            viewModel.login(onLoginSuccess)
                                        }
                                    )
                                    .testTag("login_submit_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = buttonContentColor,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "Masuk",
                                            color = buttonContentColor,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                            letterSpacing = 0.25.sp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = buttonContentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = crispColors.accentContent.copy(alpha = 0.85f),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Netplus POS • Akses Terenkripsi",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
