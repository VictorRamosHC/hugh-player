package com.hughdevelopment.player.connect

import android.content.Context
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Build
import java.security.MessageDigest

object HughSecurityManager {

    /**
     * Validates if the calling UID belongs to an approved package (NIGHT//CITY or AETHER VAULT)
     * with a matching signing certificate fingerprint.
     */
    fun validateCallingPackage(context: Context, callingUid: Int): String? {
        val pm = context.packageManager
        val packages = pm.getPackagesForUid(callingUid) ?: return null
        for (pkg in packages) {
            if (isPackageAuthorized(context, pkg)) {
                return pkg
            }
        }
        return null
    }

    /**
     * Validates that the package is in the ecosystem allowlist and shares the exact same
     * signing certificate SHA-256 fingerprint as this application.
     */
    fun isPackageAuthorized(context: Context, packageName: String): Boolean {
        if (!HughConnectContract.ALLOWED_PACKAGES.contains(packageName)) {
            return false
        }
        val ownFingerprint = getPackageCertificateFingerprint(context, context.packageName) ?: return false
        val targetFingerprint = getPackageCertificateFingerprint(context, packageName) ?: return false
        return ownFingerprint.equals(targetFingerprint, ignoreCase = true)
    }

    /**
     * Get certificate SHA-256 fingerprint of installed package.
     */
    fun getPackageCertificateFingerprint(context: Context, packageName: String): String? {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = packageInfo.signingInfo ?: return null
                val signatures = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                if (signatures.isNotEmpty()) {
                    computeSha256(signatures[0].toByteArray())
                } else null
            } else {
                @Suppress("DEPRECATION")
                val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                val signatures = packageInfo.signatures
                if (signatures != null && signatures.isNotEmpty()) {
                    computeSha256(signatures[0].toByteArray())
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(bytes)
        return hash.joinToString(":") { String.format("%02X", it) }
    }
}
