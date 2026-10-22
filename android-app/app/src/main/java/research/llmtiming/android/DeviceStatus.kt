package research.llmtiming.android

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

object DeviceStatus {
    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = ComponentName(context, TimingAccessibilityService::class.java)
        val expectedFlat = expected.flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        if (enabled.split(':').any { it.equals(expectedFlat, ignoreCase = true) }) {
            return true
        }
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val running = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return running.any { info ->
            info.resolveInfo?.serviceInfo?.let { svc ->
                svc.packageName == expected.packageName && svc.name == expected.className
            } == true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
