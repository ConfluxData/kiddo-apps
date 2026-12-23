package com.confluxdata.storyshelf

import android.content.Context
import android.content.pm.PackageManager
import java.security.MessageDigest

/** Public APK identity for OAuth registration; no private signing material is accessed. */
internal fun driveAppIdentity(context: Context): String {
    val fingerprints = runCatching {
        context.packageManager.getPackageInfo(context.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
            .signingInfo?.apkContentsSigners?.map { signature ->
                MessageDigest.getInstance("SHA-1").digest(signature.toByteArray())
                    .joinToString(":") { "%02X".format(it) }
            }.orEmpty()
    }.getOrDefault(emptyList())
    return "Package: ${context.packageName}\nSigning SHA-1: ${fingerprints.joinToString(" / ").ifEmpty { "unavailable; use signing-certificate.txt from the APK artifact" }}"
}
