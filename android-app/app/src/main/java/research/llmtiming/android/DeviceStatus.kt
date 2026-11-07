package research.llmtiming.android

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

object DeviceStatus {
    fun isAccessibilityEnabled(context: Context): Boolean {
        if (TimingAccessibilityService.isRunning()) return true
        val expected = ComponentName(context, TimingAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        if (AccessibilityIds.matches(enabled, expected.packageName, expected.className)) {
            return true
        }
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        return enabledServices(am).any { info ->
            val id = info.id.orEmpty()
            if (AccessibilityIds.matches(id, expected.packageName, expected.className)) {
                return@any true
            }
            val svc = info.resolveInfo?.serviceInfo ?: return@any false
            svc.packageName == expected.packageName &&
                (svc.name == expected.className || svc.name.endsWith(expected.shortClassName()))
        }
    }

    private fun ComponentName.shortClassName(): String = className.substringAfterLast('.')

    private fun enabledServices(am: AccessibilityManager): List<AccessibilityServiceInfo> {
        val seen = LinkedHashMap<String, AccessibilityServiceInfo>()
        val masks = intArrayOf(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK,
            AccessibilityServiceInfo.FEEDBACK_GENERIC,
            -1
        )
        for (mask in masks) {
            try {
                for (info in am.getEnabledAccessibilityServiceList(mask) ?: emptyList()) {
                    seen[info.id ?: info.toString()] = info
                }
            } catch (_: Exception) {
                // Xiaomi / Android 10 can throw or return empty for FEEDBACK_ALL_MASK
            }
        }
        return seen.values.toList()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
