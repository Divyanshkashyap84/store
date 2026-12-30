package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.max

object SecurityUtils {
    private val secureRandom = SecureRandom()
    private const val PBKDF2_ITERATIONS = 10_000
    private const val PBKDF2_KEY_BITS = 256

    const val DEFAULT_ADMIN_USERNAME = "admin"
    const val DEFAULT_ADMIN_UID = "admin"
    const val DEFAULT_BUSINESS_ID = "biz_bajrang_admin"
    const val DEFAULT_ADMIN_PASSCODE_HASH =
        "pbkdf2\$7a3f9c12e4b80156a2d4c8e09173b5f2\$974d2e78884136e94ba27876ef71a807f7c735788aa28b1420399b3d4b385eca"

    fun hashPassword(password: String): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val derived = pbkdf2(password.toCharArray(), salt)
        return "pbkdf2\$${salt.toHex()}\$${derived.toHex()}"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || password.isEmpty()) return false
        val parts = storedHash.split("$")
        if (parts.size == 3 && parts[0] == "pbkdf2") {
            val salt = parts[1].fromHexOrNull() ?: return false
            val expected = parts[2].fromHexOrNull() ?: return false
            val actual = pbkdf2(password.toCharArray(), salt)
            return MessageDigest.isEqual(expected, actual)
        }
        return false
    }

    fun validatePasswordStrength(password: String): String? {
        return when {
            password.length < 8 -> "Password must be at least 8 characters."
            password.none { it.isLetter() } -> "Password must contain at least one letter."
            password.none { it.isDigit() } -> "Password must contain at least one number."
            else -> null
        }
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { idx ->
                substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}

object AuditSanitizer {
    private val sensitiveKeys = setOf(
        "password",
        "passcode",
        "operatorpasscodehash",
        "passcodehash",
        "token",
        "idtoken",
        "secret",
        "servicerolekey",
        "credential",
        "pin"
    )

    fun sanitizeMap(raw: Map<String, Any?>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        raw.entries.take(20).forEach { (key, value) ->
            val lower = key.lowercase()
            if (sensitiveKeys.any { lower.contains(it) }) {
                result[key.take(40)] = "[REDACTED]"
            } else {
                val safeVal = value?.toString()?.take(120) ?: ""
                result[key.take(40)] = if (key.equals("logoUrl", ignoreCase = true) && safeVal.length > 64) {
                    "[LOGO_ASSET_UPDATED]"
                } else {
                    safeVal
                }
            }
        }
        return result
    }
}

object ValidationUtils {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val phoneDigitsRegex = Regex("^[0-9]{10,13}$")
    private val usernameRegex = Regex("^[a-zA-Z0-9_.-]{3,32}$")

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required."
            !emailRegex.matches(trimmed) -> "Enter a valid email address."
            else -> null
        }
    }

    fun validatePhone(phone: String, label: String = "Mobile number"): String? {
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.isEmpty() -> "$label is required."
            !phoneDigitsRegex.matches(digits) -> "$label must contain 10 to 13 digits."
            else -> null
        }
    }

    fun validateOperatorUsername(username: String): String? {
        val trimmed = username.trim()
        return when {
            trimmed.isEmpty() -> "Username is required."
            !usernameRegex.matches(trimmed) -> "Username must be 3–32 characters (letters, numbers, ., _, -)."
            else -> null
        }
    }

    fun validateInstagram(handle: String): String? {
        val trimmed = handle.trim()
        if (trimmed.isEmpty()) return "Instagram handle is required."
        if (!trimmed.startsWith("@") || trimmed.length < 3 || trimmed.contains(" ")) {
            return "Instagram handle must start with @ with no spaces."
        }
        return null
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object ImageEncodingUtils {
    fun encodeBitmapToDataUri(bitmap: Bitmap, maxDimension: Int = 512, quality: Int = 78): String {
        val scaled = scaleBitmap(bitmap, maxDimension)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        var bytes = out.toByteArray()
        var currentQuality = quality
        while (bytes.size > 160_000 && currentQuality > 35) {
            out.reset()
            currentQuality -= 10
            scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
            bytes = out.toByteArray()
        }
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }

    fun encodeUriToDataUri(context: Context, uri: Uri, maxDimension: Int = 512): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return null
                encodeBitmapToDataUri(bmp, maxDimension)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeDataUriToBitmap(dataUri: String): Bitmap? {
        if (dataUri.isBlank()) return null
        return try {
            val base64Part = if (dataUri.contains(",")) dataUri.substringAfter(",") else dataUri
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    data class EncodedMediaPayload(
        val dataUri: String,
        val mediaType: String,
        val fileSizeBytes: Int
    )

    fun encodeUriToMediaPayload(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        maxBytes: Int = 220_000
    ): EncodedMediaPayload? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return null
                val scaled = scaleBitmap(bmp, maxDimension)
                val out = ByteArrayOutputStream()
                var quality = 82
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                var bytes = out.toByteArray()
                while (bytes.size > maxBytes && quality > 35) {
                    out.reset()
                    quality -= 10
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                }
                if (bytes.size > 345_000) return null
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                EncodedMediaPayload(
                    dataUri = "data:image/jpeg;base64,$b64",
                    mediaType = "image/jpeg",
                    fileSizeBytes = bytes.size.coerceAtLeast(1)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun createTempCameraUri(context: Context): Uri {
        val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
        val file = java.io.File.createTempFile("bv_prod_", ".jpg", dir)
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDim) return source
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}

