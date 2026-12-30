package com.pickledgames.stardewvalleyguide.feedback

import android.content.Context
import android.content.pm.PackageManager
import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.model.IntegrityErrorCode
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.pickledgames.stardewvalleyguide.BuildConfig
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * An App Check token from Play Integrity (ASV-713, iOS `FeedbackAppCheck` with App Attest), which only a copy installed
 * from Google Play gets. Firebase starts here, at the first Send, under a name of its own, so no other library in the
 * app finds it; the manifest removes the provider that would start it with the app.
 */
class AppCheckProof(private val context: Context) : FeedbackProof {

    private val appCheck: FirebaseAppCheck by lazy {
        val options = FirebaseOptions.Builder()
            .setProjectId(BuildConfig.FEEDBACK_PROJECT_ID)
            .setApiKey(BuildConfig.FEEDBACK_API_KEY)
            .setApplicationId(BuildConfig.FEEDBACK_APPLICATION_ID)
            // The project's number, which Play Integrity asks for: "1:<number>:android:<id>".
            .setGcmSenderId(BuildConfig.FEEDBACK_APPLICATION_ID.split(':').getOrNull(1))
            .build()
        val app = FirebaseApp.getApps(context).firstOrNull { it.name == NAME }
            ?: FirebaseApp.initializeApp(context, options, NAME)
        app.setDataCollectionDefaultEnabled(false)
        FirebaseAppCheck.getInstance(app).apply {
            installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance(), false)
        }
    }

    override suspend fun headers(): Map<String, String> {
        val token = try {
            withTimeout(TIMEOUT_MILLIS) { appCheck.getAppCheckToken(false).await() }.token
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            throw if (isOffline(e)) FeedbackOffline(e) else e
        }
        return mapOf(
            "X-Firebase-AppCheck" to token,
            // Which app is asking: its package and signing certificate.
            "X-Android-Package" to context.packageName,
            "X-Android-Cert" to certificateFingerprint(),
        )
    }

    private fun certificateFingerprint(): String {
        val signing = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
        val certificate = signing?.run { if (hasMultipleSigners()) apkContentsSigners else signingCertificateHistory }
            ?.firstOrNull() ?: return ""
        return MessageDigest.getInstance("SHA-1").digest(certificate.toByteArray()).joinToString("") { "%02X".format(it) }
    }

    private fun isOffline(e: Exception): Boolean = generateSequence<Throwable>(e) { it.cause }.take(10).any {
        it is IOException || it is TimeoutCancellationException || it is FirebaseNetworkException ||
            it is IntegrityServiceException && it.errorCode == IntegrityErrorCode.NETWORK_ERROR
    }

    private companion object {
        const val NAME = "feedback"
        const val TIMEOUT_MILLIS = 30_000L
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> continuation.resumeWithException(error)
            task.isCanceled -> continuation.resumeWithException(IOException("canceled"))
            else -> continuation.resume(task.result)
        }
    }
}
