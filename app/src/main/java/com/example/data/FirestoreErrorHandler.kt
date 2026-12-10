package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

enum class FirestoreOperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        error: Throwable,
        operationType: FirestoreOperationType,
        path: String?
    ): FirebaseFirestoreException? {
        if (error is CancellationException) throw error

        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        val code = when (error) {
            is FirebaseFirestoreException -> error.code.name
            else -> error::class.java.simpleName
        }
        val escapedMsg = (error.message ?: "Unknown Firestore error")
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", " ")
        val escapedPath = (path ?: "")
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")

        val jsonPayload = buildString {
            append("{")
            append("\"error\":\"$escapedMsg\",")
            append("\"code\":\"$code\",")
            append("\"operationType\":\"${operationType.value}\",")
            append("\"path\":\"$escapedPath\",")
            append("\"authInfo\":{")
            append("\"userId\":\"${user?.uid ?: ""}\",")
            append("\"hasUser\":${user != null},")
            append("\"providerCount\":${user?.providerData?.size ?: 0}")
            append("}")
            append("}")
        }
        Log.e(TAG, jsonPayload, error)

        return error as? FirebaseFirestoreException
            ?: error.cause as? FirebaseFirestoreException
    }

    fun userFacingMessage(error: Throwable, fallback: String): String {
        val fs = error as? FirebaseFirestoreException
            ?: error.cause as? FirebaseFirestoreException
        return when (fs?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied by security rules. Please re-sign in and try again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Network unavailable. Changes will sync once back online."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Session expired. Please sign in with Google again."
            FirebaseFirestoreException.Code.ALREADY_EXISTS ->
                "That nickname was just claimed by someone else."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        }
    }
}
