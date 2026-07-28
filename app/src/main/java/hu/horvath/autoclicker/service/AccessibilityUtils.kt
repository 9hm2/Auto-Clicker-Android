package hu.horvath.autoclicker.service

import android.content.Context
import android.provider.Settings

/**
 * Az accessibility service engedélyezettségének ellenőrzése. Nincs rá
 * hivatalos API, ezért az ENABLED_ACCESSIBILITY_SERVICES beállítást
 * parse-oljuk — a string-logika pure függvény, unit tesztelve.
 */
object AccessibilityUtils {
    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
        return isServiceEnabled(
            enabled,
            context.packageName,
            ClickAccessibilityService::class.java.name,
        )
    }

    /**
     * @param enabledServices az ENABLED_ACCESSIBILITY_SERVICES nyers értéke,
     *   kettősponttal elválasztott `pkg/cls` vagy `pkg/.RelativeCls` bejegyzések
     */
    fun isServiceEnabled(enabledServices: String?, packageName: String, className: String): Boolean {
        if (enabledServices.isNullOrBlank()) return false
        return enabledServices.split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .any { entry -> matches(entry, packageName, className) }
    }

    private fun matches(entry: String, packageName: String, className: String): Boolean {
        val slash = entry.indexOf('/')
        if (slash <= 0 || slash == entry.length - 1) return false
        val entryPackage = entry.substring(0, slash)
        var entryClass = entry.substring(slash + 1)
        if (entryClass.startsWith(".")) {
            entryClass = entryPackage + entryClass
        }
        return entryPackage == packageName && entryClass == className
    }
}
