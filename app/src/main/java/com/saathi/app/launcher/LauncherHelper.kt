package com.saathi.app.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.saathi.app.model.UserRole

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val iconBitmap: ImageBitmap? = null,
    val isPinnedDefault: Boolean = false
)

object LauncherHelper {

    private const val PREFS_NAME = "saathi_launcher_prefs"
    private const val KEY_SAVED_ROLE = "saved_role"
    private const val KEY_PINNED_PACKAGES = "pinned_packages"
    private const val KEY_HAS_CUSTOM_PINS = "has_custom_pins"

    private val defaultPinnedKeywords = listOf(
        "dialer", "phone", "contacts", "whatsapp", "messaging", "mms",
        "messages", "camera", "gallery", "photos", "youtube", "chrome",
        "calculator", "clock", "deskclock"
    )

    fun isHomeLaunchIntent(intent: Intent?): Boolean {
        return intent?.categories?.contains(Intent.CATEGORY_HOME) == true
    }

    fun isDefaultHomeLauncher(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    fun createSetDefaultLauncherIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun loadInstalledApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val apps = ArrayList<InstalledAppInfo>(resolveInfos.size)
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                .ifEmpty { pkg }
            val drawable = runCatching { info.loadIcon(pm) }.getOrNull()
            val iconBitmap = drawable?.toSafeImageBitmap()
            val pkgLower = pkg.lowercase()
            val labelLower = label.lowercase()
            val isPinnedDefault = defaultPinnedKeywords.any { kw ->
                pkgLower.contains(kw) || labelLower.contains(kw)
            }

            apps.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    iconBitmap = iconBitmap,
                    isPinnedDefault = isPinnedDefault
                )
            )
        }
        return apps.sortedBy { it.label.lowercase() }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Resolves and launches the installed external "Digital Guard Shield" app from Launcher apps.
     * Returns false if not installed or unable to start so callers can fall back gracefully.
     */
    fun launchExternalDigitalGuardApp(context: Context): Boolean {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos: List<ResolveInfo> = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        val candidates = resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
            pkg to label
        }
        val targetPackage = findMatchingDigitalGuardPackage(candidates, context.packageName) ?: return false
        return launchApp(context, targetPackage)
    }

    internal fun findMatchingDigitalGuardPackage(
        candidates: List<Pair<String, String>>,
        ownPackage: String
    ): String? {
        val eligible = candidates
            .map { (pkg, label) ->
                pkg.trim() to label.trim().replace(Regex("\\s+"), " ")
            }
            .filter { (pkg, _) -> pkg.isNotBlank() && pkg != ownPackage }

        return eligible.firstOrNull { (_, label) -> label.equals("Digital Guard Shield", ignoreCase = true) }?.first
            ?: eligible.firstOrNull { (_, label) -> label.contains("digital guard shield", ignoreCase = true) }?.first
            ?: eligible.firstOrNull { (_, label) -> label.equals("Digital Guard", ignoreCase = true) }?.first
            ?: eligible.firstOrNull { (pkg, label) ->
                label.contains("digital guard", ignoreCase = true) ||
                    pkg.contains("digitalguard", ignoreCase = true) ||
                    pkg.contains("digital_guard", ignoreCase = true)
            }?.first
    }

    fun dialPhoneNumber(context: Context, phoneNumber: String): Boolean {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' }
        if (sanitized.isEmpty()) return false
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(dialIntent)
            true
        }.getOrDefault(false)
    }

    fun openSystemSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppPermissionsSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    fun getDeviceBatteryPercent(context: Context): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        return if (pct in 0..100) pct else 84
    }

    fun saveRole(context: Context, role: UserRole?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (role == null) remove(KEY_SAVED_ROLE) else putString(KEY_SAVED_ROLE, role.name)
        }.apply()
    }

    fun getSavedRole(context: Context): UserRole? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SAVED_ROLE, null) ?: return null
        return runCatching { UserRole.valueOf(raw) }.getOrNull()
    }

    fun getPinnedPackages(context: Context, installedApps: List<InstalledAppInfo>): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_HAS_CUSTOM_PINS, false)) {
            return prefs.getStringSet(KEY_PINNED_PACKAGES, emptySet()) ?: emptySet()
        }
        val defaults = installedApps.filter { it.isPinnedDefault }.map { it.packageName }.toSet()
        return if (defaults.isNotEmpty()) defaults else installedApps.take(6).map { it.packageName }.toSet()
    }

    fun savePinnedPackages(context: Context, pinnedPackages: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_HAS_CUSTOM_PINS, true)
            .putStringSet(KEY_PINNED_PACKAGES, pinnedPackages)
            .apply()
    }

    private fun Drawable.toSafeImageBitmap(sizePx: Int = 128): ImageBitmap? {
        return runCatching {
            if (this is BitmapDrawable && bitmap != null) {
                bitmap.asImageBitmap()
            } else {
                val width = intrinsicWidth.takeIf { it > 0 } ?: sizePx
                val height = intrinsicHeight.takeIf { it > 0 } ?: sizePx
                val clampedW = width.coerceAtMost(sizePx)
                val clampedH = height.coerceAtMost(sizePx)
                val bmp = Bitmap.createBitmap(clampedW, clampedH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                setBounds(0, 0, canvas.width, canvas.height)
                draw(canvas)
                bmp.asImageBitmap()
            }
        }.getOrNull()
    }
}
