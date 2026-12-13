package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Normalizes Indonesian or international phone numbers into strict E.164 format (+62...).
 * Returns null if the input does not contain a valid mobile phone number length.
 */
fun normalizeIndonesianPhoneNumber(rawInput: String): String? {
    val cleaned = rawInput.trim().replace(Regex("[\\s\\-().]"), "")
    if (cleaned.isEmpty()) return null

    val e164 = when {
        cleaned.startsWith("+") -> "+" + cleaned.drop(1).filter { it.isDigit() }
        cleaned.startsWith("0") -> "+62" + cleaned.drop(1).filter { it.isDigit() }
        cleaned.startsWith("62") -> "+" + cleaned.filter { it.isDigit() }
        cleaned.startsWith("8") -> "+62" + cleaned.filter { it.isDigit() }
        else -> return null
    }

    return if (Regex("^\\+[1-9][0-9]{7,14}$").matches(e164)) e164 else null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Tidak dapat membuka Google Sign-In tanpa konteks Activity.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Konfigurasi Google Sign-In belum tersedia.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipe kredensial tidak dikenali.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Gagal masuk dengan Google.")
        }
    }
}

fun sendPhoneOtp(
    context: Context,
    rawPhoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken, normalizedPhone: String) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
) {
    val normalizedPhone = normalizeIndonesianPhoneNumber(rawPhoneNumber)
    if (normalizedPhone == null) {
        onError("Masukkan nomor HP yang valid (contoh: 081234567890 atau +6281234567890).")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onError("Tidak dapat memverifikasi nomor HP tanpa konteks Activity.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("Auth", "Auto phone credential sign-in failed", e)
                    onError(mapPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w("Auth", "Phone OTP verification failed", e)
            onError(mapPhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token, normalizedPhone)
        }
    }

    val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(normalizedPhone)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        optionsBuilder.setForceResendingToken(resendToken)
    }

    try {
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    } catch (e: Exception) {
        Log.e("Auth", "Failed to start PhoneAuthProvider", e)
        onError(mapPhoneAuthError(e))
    }
}

fun verifyPhoneOtpCode(
    verificationId: String,
    otpCode: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanCode = otpCode.trim()
    if (cleanCode.length < 6) {
        onError("Masukkan 6 digit kode OTP yang dikirim ke SMS Anda.")
        return
    }
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            Firebase.auth.signInWithCredential(credential).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Phone OTP code sign-in failed", e)
            onError(mapPhoneAuthError(e))
        }
    }
}

private fun mapPhoneAuthError(e: Exception): String {
    val rawMsg = e.message.orEmpty()
    val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    return when {
        e is FirebaseTooManyRequestsException ->
            "Terlalu banyak permintaan kode OTP dari perangkat ini. Silakan coba lagi beberapa menit lagi."
        errorCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            rawMsg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            rawMsg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
            rawMsg.contains("not enabled", ignoreCase = true) ->
            "Login Nomor HP belum diaktifkan di Firebase Console (Authentication > Sign-in method > Phone). Silakan gunakan tombol Masuk dengan Google di atas."
        errorCode == "ERROR_CAPTCHA_CHECK_FAILED" ||
            errorCode == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
            errorCode == "ERROR_APP_NOT_AUTHORIZED" ||
            rawMsg.contains("Recaptcha", ignoreCase = true) ||
            rawMsg.contains("Integrity", ignoreCase = true) ||
            rawMsg.contains("Play Store", ignoreCase = true) ||
            rawMsg.contains("17499") ->
            "Verifikasi Play Integrity / reCAPTCHA untuk OTP SMS gagal pada perangkat/emulator ini (pastikan layanan Play Store aktif dan Phone Auth + SHA-1/reCAPTCHA dikonfigurasi di Firebase Console). Silakan gunakan Masuk dengan Google."
        errorCode == "ERROR_INVALID_VERIFICATION_CODE" ->
            "Kode OTP tidak cocok. Periksa kembali SMS yang Anda terima."
        errorCode == "ERROR_SESSION_EXPIRED" ->
            "Sesi OTP sudah kedaluwarsa. Silakan kirim ulang kode OTP."
        e is FirebaseAuthInvalidCredentialsException ->
            "Nomor HP atau kode OTP tidak valid."
        else -> e.localizedMessage ?: "Gagal memproses autentikasi nomor HP. Gunakan Masuk dengan Google sebagai alternatif."
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
