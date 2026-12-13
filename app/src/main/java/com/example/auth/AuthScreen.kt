package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.FunDramaLogo
import com.example.ui.theme.*
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    enableAutoSignIn: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isPhoneLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showPolicyDialog by remember { mutableStateOf(false) }

    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var sentPhoneDisplay by remember { mutableStateOf("") }
    var resendCountdownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(enableAutoSignIn) {
        if (enableAutoSignIn) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    LaunchedEffect(resendCountdownSec) {
        if (resendCountdownSec > 0) {
            delay(1000L)
            resendCountdownSec -= 1
        }
    }

    val isBusy = isGoogleLoading || isPhoneLoading

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Cinematic backdrop
        Image(
            painter = painterResource(R.drawable.img_hero_imperial),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBlack.copy(alpha = 0.45f),
                            0.4f to ObsidianBlack.copy(alpha = 0.85f),
                            0.62f to ObsidianBlack
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FunDramaLogo()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Panggung Drama China Premium",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tonton drama Kerajaan, CEO, Fantasi, dan Balas Dendam dengan subtitle Indonesia & kualitas adaptif hingga 1080P.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(22.dp),
                color = SurfaceObsidian.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SurfaceCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Masuk atau Daftar Akun",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Gunakan Nomor HP (SMS OTP) atau akun Google untuk menyinkronkan favorit, riwayat, dan VIP Anda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    FeatureBullet(Icons.Filled.Hd, "Streaming HLS & MP4 adaptif hingga 1080P")
                    FeatureBullet(Icons.Filled.Subtitles, "Subtitle Indonesia & English terintegrasi")
                    FeatureBullet(Icons.Filled.WorkspacePremium, "Paket VIP fleksibel via verifikasi WhatsApp")

                    Spacer(modifier = Modifier.height(16.dp))

                    if (errorMessage != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = CoralError.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFCA5A5)
                            )
                        }
                    }

                    if (infoMessage != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = GoldSoft,
                            border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = infoMessage ?: "",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChampagneGold
                            )
                        }
                    }

                    // --- GOOGLE SIGN-IN (PRIMARY PROVISIONED PROVIDER) ---
                    Button(
                        onClick = {
                            isGoogleLoading = true
                            errorMessage = null
                            infoMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isGoogleLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isGoogleLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isGoogleLoading = false
                                }
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonRed,
                            contentColor = TextPrimary
                        )
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = TextPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Menghubungkan Google...")
                        } else {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Masuk / Daftar dengan Google",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = SurfaceCardBorder)
                        Text(
                            text = "atau",
                            modifier = Modifier.padding(horizontal = 12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = SurfaceCardBorder)
                    }

                    // --- PHONE NUMBER OTP LOGIN SECTION ---
                    if (verificationId == null) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = {
                                phoneInput = it
                                errorMessage = null
                            },
                            label = { Text("Nomor HP (contoh: 081234567890)") },
                            placeholder = { Text("08xxxxxxxxxx / +628xxxxxxxxxx", color = TextMuted) },
                            leadingIcon = {
                                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = ImperialGold)
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ImperialGold,
                                unfocusedBorderColor = SurfaceCardBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = ChampagneGold,
                                unfocusedLabelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_number_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                isPhoneLoading = true
                                errorMessage = null
                                infoMessage = null
                                sendPhoneOtp(
                                    context = context,
                                    rawPhoneNumber = phoneInput,
                                    scope = scope,
                                    onCodeSent = { verId, token, normalized ->
                                        isPhoneLoading = false
                                        verificationId = verId
                                        resendToken = token
                                        sentPhoneDisplay = normalized
                                        resendCountdownSec = 60
                                        infoMessage = "Kode OTP telah dikirim via SMS ke $normalized."
                                    },
                                    onAutoVerified = {
                                        isPhoneLoading = false
                                        onAuthSuccess()
                                    },
                                    onError = { msg ->
                                        isPhoneLoading = false
                                        errorMessage = msg
                                    }
                                )
                            },
                            enabled = !isBusy && phoneInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("send_otp_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ImperialGold),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = GoldSoft.copy(alpha = 0.4f),
                                contentColor = ChampagneGold
                            )
                        ) {
                            if (isPhoneLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ChampagneGold,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mengirim Kode OTP...")
                            } else {
                                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Masuk dengan Nomor HP (OTP)", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Verifikasi OTP SMS memerlukan Play Store aktif atau browser reCAPTCHA serta aktivasi Phone di Firebase Console.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { raw ->
                                otpInput = raw.filter { it.isDigit() }.take(6)
                                errorMessage = null
                            },
                            label = { Text("Kode OTP 6 Digit ($sentPhoneDisplay)") },
                            placeholder = { Text("Masukkan 6 digit OTP", color = TextMuted) },
                            leadingIcon = {
                                Icon(Icons.Filled.Sms, contentDescription = null, tint = ImperialGold)
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ImperialGold,
                                unfocusedBorderColor = SurfaceCardBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_code_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                val verId = verificationId ?: return@Button
                                isPhoneLoading = true
                                errorMessage = null
                                verifyPhoneOtpCode(
                                    verificationId = verId,
                                    otpCode = otpInput,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isPhoneLoading = false
                                        onAuthSuccess()
                                    },
                                    onError = { msg ->
                                        isPhoneLoading = false
                                        errorMessage = msg
                                    }
                                )
                            },
                            enabled = !isBusy && otpInput.length == 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("verify_otp_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ImperialGold,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            if (isPhoneLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ObsidianBlack,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Verifikasi OTP & Masuk", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                enabled = !isBusy,
                                onClick = {
                                    verificationId = null
                                    otpInput = ""
                                    infoMessage = null
                                    errorMessage = null
                                }
                            ) {
                                Text("Ubah Nomor HP", color = TextSecondary)
                            }
                            TextButton(
                                enabled = !isBusy && resendCountdownSec == 0,
                                onClick = {
                                    isPhoneLoading = true
                                    errorMessage = null
                                    sendPhoneOtp(
                                        context = context,
                                        rawPhoneNumber = sentPhoneDisplay,
                                        resendToken = resendToken,
                                        scope = scope,
                                        onCodeSent = { verId, token, normalized ->
                                            isPhoneLoading = false
                                            verificationId = verId
                                            resendToken = token
                                            resendCountdownSec = 60
                                            infoMessage = "Kode OTP baru dikirim ke $normalized."
                                        },
                                        onAutoVerified = {
                                            isPhoneLoading = false
                                            onAuthSuccess()
                                        },
                                        onError = { msg ->
                                            isPhoneLoading = false
                                            errorMessage = msg
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("resend_otp_button")
                            ) {
                                Text(
                                    text = if (resendCountdownSec > 0) "Kirim Ulang (${resendCountdownSec}d)" else "Kirim Ulang OTP",
                                    color = if (resendCountdownSec > 0) TextMuted else ChampagneGold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = { showPolicyDialog = true }) {
                        Text(
                            text = "Kebijakan Privasi & Ketentuan Layanan FUN DRAMA",
                            style = MaterialTheme.typography.labelSmall,
                            color = ImperialGold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            containerColor = SurfaceObsidian,
            title = { Text("Privasi & Ketentuan Layanan", color = TextPrimary) },
            text = {
                Text(
                    "FUN DRAMA menggunakan autentikasi Google dan verifikasi Nomor HP (OTP) Firebase yang aman untuk menyimpan profil, daftar favorit, riwayat menonton, dan status langganan VIP Anda. Pembayaran VIP hanya aktif setelah diverifikasi oleh Admin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showPolicyDialog = false }) {
                    Text("Mengerti", color = ImperialGold)
                }
            }
        )
    }
}

@Composable
private fun FeatureBullet(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}
