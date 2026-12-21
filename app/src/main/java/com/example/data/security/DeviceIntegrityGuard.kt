package com.example.data.security

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.BuildConfig
import java.io.File
import java.security.MessageDigest

/**
 * Play-Policy compliant Device Integrity & Anti-App-Cloning Guard.
 *
 * Uses privacy-safe identifiers (SHA-256 hash of ANDROID_ID + non-sensitive device build properties)
 * without invoking MediaDrm HALs or requesting restricted permissions (no IMEI, no MAC, no READ_PHONE_STATE).
 *
 * Detects app cloners, dual-app spaces (MIUI Dual Apps, Samsung Dual Messenger, OnePlus/Oppo/Vivo
 * App Cloner, Parallel Space, VirtualXposed, Dual Space, Shelter/Island secondary profiles)
 * so cloned instances cannot connect to servers or use app features.
 */
data class DeviceIntegrityResult(
    val isCloned: Boolean,
    val reason: String,
    val deviceIdHash: String
)

object DeviceIntegrityGuard {
    private val CLONER_PATH_TOKENS = listOf(
        "parallel",
        "virtual",
        "dualapp",
        "dualspace",
        "multispace",
        "multiapp",
        "clone",
        "cloner",
        "dkplugin",
        "excean",
        "ludashi",
        "excelliance",
        "polestar",
        "com.lbe.",
        "io.va.",
        "com.qihoo.magic",
        "com.bly.dkplat",
        "com.ludashi.",
        "com.excelliance.",
        "com.polestar.",
        "com.oasisfeng.island",
        "net.typeblog.shelter",
        "/999/",
        "/user/999",
        "/user/95",
        "/user/150"
    )

    private val CLONER_SO_TOKENS = listOf(
        "libva++",
        "libvirtual",
        "liblbe",
        "libdk",
        "libparallel",
        "libclone",
        "libdual",
        "libxposed",
        "libepic",
        "libsandhook"
    )

    private val USER_ID_PATH_REGEX = Regex("/data/user/(\\d+)/")

    @Volatile
    private var cachedResult: DeviceIntegrityResult? = null

    fun isEmulator(): Boolean {
        val fp = Build.FINGERPRINT.orEmpty()
        if (fp.equals("robolectric", ignoreCase = true)) return false
        return matchesEmulatorSignals(
            fingerprint = fp,
            model = Build.MODEL.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            board = Build.BOARD.orEmpty()
        )
    }

    fun matchesEmulatorSignals(
        fingerprint: String,
        model: String,
        manufacturer: String,
        brand: String,
        device: String,
        hardware: String,
        product: String,
        board: String = ""
    ): Boolean {
        val fp = fingerprint.lowercase()
        if (fp == "robolectric") return false
        val mdl = model.lowercase()
        val mfg = manufacturer.lowercase()
        val brd = brand.lowercase()
        val dev = device.lowercase()
        val hw = hardware.lowercase()
        val prod = product.lowercase()
        val bd = board.lowercase()
        return fp.startsWith("generic") ||
            fp.startsWith("unknown") ||
            fp.contains("emulator") ||
            fp.contains("sdk_gphone") ||
            fp.contains("aosp_cf") ||
            fp.contains("cutf") ||
            fp.contains("vsoc") ||
            mdl.contains("google_sdk") ||
            mdl.contains("emulator") ||
            mdl.contains("android sdk built for") ||
            mdl.contains("sdk_gphone") ||
            mdl.contains("cuttlefish") ||
            mfg.contains("genymotion") ||
            (brd.startsWith("generic") && dev.startsWith("generic")) ||
            dev.contains("vsoc") ||
            dev.contains("emu64") ||
            hw.contains("goldfish") ||
            hw.contains("ranchu") ||
            hw.contains("cutf") ||
            hw.contains("virtio") ||
            hw.contains("qemu") ||
            hw.contains("vbox86") ||
            bd.contains("cutf") ||
            bd.contains("goldfish") ||
            bd.contains("ranchu") ||
            prod.contains("sdk_gphone") ||
            prod.contains("sdk_x86") ||
            prod.contains("sdk_arm") ||
            prod.contains("vbox86p") ||
            prod.contains("aosp_cf") ||
            prod.contains("cf_x86") ||
            prod.contains("cf_arm") ||
            prod.contains("emu64") ||
            prod.contains("emulator") ||
            prod.contains("simulator")
    }

    fun evaluate(context: Context): DeviceIntegrityResult {
        cachedResult?.let { return it }
        val appContext = context.applicationContext

        // Exempt Android emulators from device multi-account caps and return empty deviceIdHash
        if (isEmulator()) {
            return DeviceIntegrityResult(
                isCloned = false,
                reason = "",
                deviceIdHash = ""
            ).also { cachedResult = it }
        }

        val deviceHash = computeDeviceFingerprintHash(appContext)

        // Allow local JVM / Robolectric unit tests to run cleanly
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return DeviceIntegrityResult(
                isCloned = false,
                reason = "",
                deviceIdHash = deviceHash
            ).also { cachedResult = it }
        }

        val uidProfileId = Process.myUid() / 100_000
        val filesPath = runCatching { appContext.filesDir.absolutePath }.getOrDefault("")
        val codePath = runCatching { appContext.packageCodePath }.getOrDefault("")
        val mapsSnippet = readProcSelfMapsSample()

        val evaluation = evaluateSignals(
            actualPackageName = appContext.packageName,
            expectedPackageName = BuildConfig.APPLICATION_ID,
            androidUserId = uidProfileId,
            filesDirPath = filesPath,
            packageCodePath = codePath,
            procMapsSample = mapsSnippet,
            deviceIdHash = deviceHash
        )
        cachedResult = evaluation
        return evaluation
    }

    /**
     * Pure deterministic evaluator for runtime integrity checks and unit testing.
     */
    fun evaluateSignals(
        actualPackageName: String,
        expectedPackageName: String,
        androidUserId: Int,
        filesDirPath: String,
        packageCodePath: String,
        procMapsSample: String,
        deviceIdHash: String
    ): DeviceIntegrityResult {
        if (expectedPackageName.isNotBlank() && actualPackageName != expectedPackageName) {
            return DeviceIntegrityResult(
                isCloned = true,
                reason = "Modified or repackaged app identity detected.",
                deviceIdHash = deviceIdHash
            )
        }

        if (androidUserId != 0) {
            return DeviceIntegrityResult(
                isCloned = true,
                reason = "Dual App / Secondary Profile (User #$androidUserId) is not supported. Please open the original Voktalk app.",
                deviceIdHash = deviceIdHash
            )
        }

        val normalizedFiles = filesDirPath.lowercase()
        val normalizedCode = packageCodePath.lowercase()

        val matchedUserPath = USER_ID_PATH_REGEX.find(normalizedFiles)
        if (matchedUserPath != null) {
            val pathUserId = matchedUserPath.groupValues.getOrNull(1)?.toIntOrNull() ?: 0
            if (pathUserId != 0) {
                return DeviceIntegrityResult(
                    isCloned = true,
                    reason = "Cloned storage profile (User #$pathUserId) detected. Server access is disabled.",
                    deviceIdHash = deviceIdHash
                )
            }
        }

        // Virtual container apps often nest the package inside another app's data directory
        if (normalizedFiles.isNotBlank() && expectedPackageName.isNotBlank()) {
            val expectedLower = expectedPackageName.lowercase()
            val expectedPrefixes = listOf(
                "/data/user/0/$expectedLower",
                "/data/data/$expectedLower"
            )
            val isStandardDataPath = expectedPrefixes.any { normalizedFiles.startsWith(it) }
            if (!isStandardDataPath && normalizedFiles.contains("/data/")) {
                return DeviceIntegrityResult(
                    isCloned = true,
                    reason = "Virtual container or app cloner environment detected.",
                    deviceIdHash = deviceIdHash
                )
            }
        }

        val clonerHit = CLONER_PATH_TOKENS.firstOrNull { token ->
            normalizedFiles.contains(token) || normalizedCode.contains(token)
        }
        if (clonerHit != null) {
            return DeviceIntegrityResult(
                isCloned = true,
                reason = "App cloning environment detected ($clonerHit). Please install Voktalk directly from Google Play.",
                deviceIdHash = deviceIdHash
            )
        }

        val normalizedMaps = procMapsSample.lowercase()
        val soHit = CLONER_SO_TOKENS.firstOrNull { token -> normalizedMaps.contains(token) }
        if (soHit != null) {
            return DeviceIntegrityResult(
                isCloned = true,
                reason = "Virtualization hook detected ($soHit). Server features are disabled for safety.",
                deviceIdHash = deviceIdHash
            )
        }

        return DeviceIntegrityResult(
            isCloned = false,
            reason = "",
            deviceIdHash = deviceIdHash
        )
    }

    @SuppressLint("HardwareIds")
    fun computeDeviceFingerprintHash(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        }.getOrDefault("")
        val hardwareSalt = listOf(
            Build.MANUFACTURER.orEmpty(),
            Build.BRAND.orEmpty(),
            Build.MODEL.orEmpty(),
            Build.DEVICE.orEmpty(),
            Build.BOARD.orEmpty(),
            Build.HARDWARE.orEmpty()
        ).joinToString("|")
        val rawMaterial = "voktalk_dev_v1|$androidId|$hardwareSalt"
        return sha256Hex(rawMaterial).take(32)
    }

    private fun readProcSelfMapsSample(): String {
        return try {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.canRead()) return ""
            val sb = StringBuilder()
            mapsFile.useLines { seq ->
                seq.take(450).forEach { line ->
                    if (line.contains(".so") || line.contains("/data/")) {
                        sb.append(line).append('\n')
                    }
                }
            }
            sb.toString()
        } catch (_: Throwable) {
            ""
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
