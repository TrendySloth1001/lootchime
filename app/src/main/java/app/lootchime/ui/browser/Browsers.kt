package app.lootchime.ui.browser

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsService
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** A browser installed on the phone. */
data class BrowserApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isDefault: Boolean,
    /** Can show a Custom Tab (the "in-app browser"). */
    val customTabs: Boolean,
    /** Can show a private Custom Tab that keeps no history or cookies. */
    val privateTabs: Boolean,
)

object Browsers {
    private val probe: Intent
        get() = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)

    /** Installed browsers, default first. Loads icons, so call it off the main thread. */
    fun installed(context: Context): List<BrowserApp> {
        val pm = context.packageManager
        val default = defaultPackage(context)
        val tabs = customTabsPackages(context)
        return pm.queryActivities(probe)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { pkg ->
                BrowserApp(
                    packageName = pkg,
                    label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg),
                    icon = runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
                    isDefault = pkg == default,
                    customTabs = pkg in tabs,
                    privateTabs = pkg in tabs && CustomTabsClient.isEphemeralBrowsingSupported(context, pkg),
                )
            }
            .sortedWith(compareByDescending<BrowserApp> { it.isDefault }.thenBy { it.label.lowercase() })
    }

    /** The browser the user set as default, or null if they haven't picked one. */
    fun defaultPackage(context: Context): String? =
        context.packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            ?.takeIf { it != "android" } // "android" is the system chooser

    /** The browser that serves in-app Custom Tabs: the default one if it can, else any that can. */
    fun customTabsPackage(context: Context): String? = CustomTabsClient.getPackageName(context, null)

    fun isInstalled(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.isSuccess

    fun supportsPrivateTabs(context: Context, pkg: String): Boolean =
        CustomTabsClient.isEphemeralBrowsingSupported(context, pkg)

    private fun customTabsPackages(context: Context): Set<String> =
        context.packageManager.queryServices(Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION))
            .map { it.serviceInfo.packageName }
            .toSet()

    private fun PackageManager.queryActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }

    private fun PackageManager.queryServices(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            queryIntentServices(intent, 0)
        }
}
