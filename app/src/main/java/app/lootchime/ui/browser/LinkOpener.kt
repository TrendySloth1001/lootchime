package app.lootchime.ui.browser

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import app.lootchime.data.model.LinkTarget

/** Opens web links the way the user asked: in-app, in a chosen browser, and optionally private. */
object LinkOpener {

    sealed interface Result {
        data object Opened : Result
        /** The saved browser is gone or nothing can open the link; ask the user instead. */
        data object NeedsChoice : Result
        data class Failed(val message: String) : Result
    }

    fun open(context: Context, url: String, target: LinkTarget, private: Boolean, toolbarColor: Int): Result {
        val uri = Uri.parse(url)
        // Play Store links go straight to the Play Store app, whatever the browser setting.
        if (isPlayStore(uri)) openInPlayStore(context, uri)?.let { return it }
        return when (target) {
            LinkTarget.Ask -> Result.NeedsChoice
            LinkTarget.InApp -> {
                val pkg = Browsers.customTabsPackage(context) ?: return Result.NeedsChoice
                customTab(context, uri, pkg, private, toolbarColor)
            }
            is LinkTarget.App -> {
                val pkg = target.packageName
                when {
                    !Browsers.isInstalled(context, pkg) -> Result.NeedsChoice
                    // Private browsing is only exposed to other apps through Custom Tabs.
                    private -> customTab(context, uri, pkg, private = true, toolbarColor)
                    else -> launch(context, Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))
                }
            }
        }
    }

    private const val PLAY_STORE = "com.android.vending"

    fun isPlayStore(uri: Uri) = uri.scheme == "market" || uri.host == "play.google.com"

    /** Opens a Play Store link (or a "market://" one) in the Play Store app; null if it isn't installed. */
    fun openInPlayStore(context: Context, uri: Uri): Result? {
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(PLAY_STORE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.fold(
            { Result.Opened },
            { if (uri.scheme == "market") Result.Failed("The Play Store isn't installed") else null },
        )
    }

    private fun customTab(context: Context, uri: Uri, pkg: String, private: Boolean, toolbarColor: Int): Result {
        if (private && !Browsers.supportsPrivateTabs(context, pkg)) {
            return Result.Failed("This browser can't open private tabs")
        }
        val colors = CustomTabColorSchemeParams.Builder().setToolbarColor(toolbarColor).build()
        val tab = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_ON)
            .setDefaultColorSchemeParams(colors)
            .setEphemeralBrowsingEnabled(private)
            .build()
        tab.intent.setPackage(pkg)
        return runCatching { tab.launchUrl(context, uri) }.fold(
            { Result.Opened },
            { if (it is ActivityNotFoundException) Result.NeedsChoice else Result.Failed("Couldn't open the link") },
        )
    }

    private fun launch(context: Context, intent: Intent): Result =
        runCatching { context.startActivity(intent) }.fold(
            { Result.Opened },
            { if (it is ActivityNotFoundException) Result.NeedsChoice else Result.Failed("Couldn't open the link") },
        )
}
