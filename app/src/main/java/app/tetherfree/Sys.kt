package app.tetherfree

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.os.Bundle

/** 시스템 상태 읽기와 설정 화면 이동. */
object Sys {
    private const val FRAGMENT_ARG_KEY = ":settings:fragment_args_key"

    fun devOptionsOn(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0

    /** null 은 읽을 수 없다는 뜻이다. */
    fun wirelessDebuggingOn(context: Context): Boolean? = try {
        Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) != 0
    } catch (_: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    fun wifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    private fun settingsAt(action: String, key: String) = Intent(action)
        .putExtra(FRAGMENT_ARG_KEY, key)
        .putExtra(":settings:show_fragment_args", Bundle().apply { putString(FRAGMENT_ARG_KEY, key) })

    /** 휴대전화 정보 화면을 열고 '소프트웨어 정보'를 강조한다. */
    fun openSoftwareInfo(context: Context) = launch(context,
        settingsAt(Settings.ACTION_DEVICE_INFO_SETTINGS, "software_info"))

    /** 개발자 옵션을 열고 '무선 디버깅' 줄을 강조한다. */
    fun openWirelessDebugging(context: Context) = launch(context,
        settingsAt(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "toggle_adb_wireless"))

    fun openSims(context: Context) {
        if (!launch(context, Intent("android.settings.MANAGE_ALL_SIM_PROFILES_SETTINGS")))
            launch(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    fun openApns(context: Context, sub: Int = -1) {
        val intent = Intent(Settings.ACTION_APN_SETTINGS)
        if (sub >= 0) intent.putExtra(android.telephony.SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX, sub)
        if (!launch(context, intent)) launch(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    fun openWifi(context: Context) = launch(context, Intent(Settings.ACTION_WIFI_SETTINGS))

    fun openNotificationSettings(context: Context) = launch(context,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))

    /** 핫스팟 설정. 삼성, AOSP 순서로 시도하고 안 되면 연결 설정을 연다. */
    fun openHotspot(context: Context) {
        val candidates = listOf(
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity")),
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.TetherSettings")),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
        for (intent in candidates) if (launch(context, intent)) return
    }

    private fun launch(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
