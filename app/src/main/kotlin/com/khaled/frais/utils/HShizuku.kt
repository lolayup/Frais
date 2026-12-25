package com.khaled.frais.utils

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.InputEvent
import android.view.KeyEvent
import androidx.annotation.RequiresApi
import com.khaled.frais.BuildConfig
import moe.shizuku.server.IShizukuService
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

object HShizuku {
    val isRoot get() = RootHelper.isRootAvailable() || runCatching { Shizuku.getUid() == 0 }.getOrDefault(false)
    private val callerPackage get() = if (isRoot) BuildConfig.APPLICATION_ID else "com.android.shell"

    internal fun asInterface(className: String, original: IBinder?): Any? {
        if (original == null) return null
        return runCatching {
            Class.forName("$className\$Stub").run {
                if (HTarget.P) HiddenApiBypass.invoke(this, null, "asInterface", ShizukuBinderWrapper(original))
                else getMethod("asInterface", IBinder::class.java).invoke(null, ShizukuBinderWrapper(original))
            }
        }.getOrNull()
    }

    internal fun asInterface(className: String, serviceName: String): Any? {
        if (!ShizukuHelper.isShizukuGranted()) return null
        val serviceBinder = runCatching { SystemServiceHelper.getSystemService(serviceName) }.getOrNull() ?: return null
        return asInterface(className, serviceBinder)
    }

    val lockScreen: Boolean
        get() {
            if (RootHelper.isRootAvailable()) {
                return RootHelper.execute("input keyevent KEYCODE_POWER").first == 0
            }
            return runCatching {
                val input = asInterface("android.hardware.input.IInputManager", Context.INPUT_SERVICE) ?: return false
                val inject = input::class.java.getMethod(
                    "injectInputEvent", InputEvent::class.java, Int::class.java
                )
                val now = SystemClock.uptimeMillis()
                inject.invoke(
                    input, KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_POWER, 0), 0
                )
                inject.invoke(
                    input, KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_POWER, 0), 0
                )
                true
            }.getOrElse {
                HLog.e(it)
                false
            }
        }

    fun forceStopApp(packageName: String): Boolean {
        if (RootHelper.isRootAvailable()) {
            return RootHelper.execute("am force-stop $packageName").first == 0
        }
        return runCatching {
            val am = asInterface("android.app.IActivityManager", Context.ACTIVITY_SERVICE) ?: return false
            if (HTarget.P) HiddenApiBypass.invoke(
                am::class.java, am, "forceStopPackage", packageName, HPackages.myUserId
            ) else am::class.java.getMethod(
                "forceStopPackage", String::class.java, Int::class.java
            ).invoke(
                am, packageName, HPackages.myUserId
            )
            true
        }.getOrElse {
            HLog.e(it)
            false
        }
    }

    fun getRunningServices(max: Int = 100): List<String> = runCatching {
        val am = asInterface("android.app.IActivityManager", Context.ACTIVITY_SERVICE) ?: return emptyList()
        val services = am::class.java.getMethod("getRunningServices", Int::class.java).invoke(am, max) as List<*>
        services.mapNotNull {
            val info = it as? android.app.ActivityManager.RunningServiceInfo
            info?.service?.packageName
        }.distinct()
    }.getOrElse { emptyList() }

    fun setAppDisabled(packageName: String, disabled: Boolean): Boolean {
        HPackages.getApplicationInfoOrNull(packageName) ?: return false
        if (disabled) forceStopApp(packageName)

        val targetUserId = HPackages.myUserId


        val commands = if (disabled) {
            listOf(
                "cmd package disable-user --user $targetUserId $packageName",
                "cmd package disable --user $targetUserId $packageName",
                "pm disable-user --user $targetUserId $packageName",
                "pm disable $packageName"
            )
        } else {
            listOf(
                "cmd package enable --user $targetUserId $packageName",
                "pm enable $packageName",
                "pm enable-user --user $targetUserId $packageName",
                "pm unhide $packageName"
            )
        }

        for (cmd in commands) {
            runCatching {
                execute(cmd)
            }
            if (HPackages.isAppDisabled(packageName) == disabled) {
                return true
            }
        }


        runCatching {
            val pm = asInterface("android.content.pm.IPackageManager", "package") ?: return@runCatching
            val newState = when {
                !disabled -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                isRoot -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                else -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
            }
            pm::class.java.getMethod(
                "setApplicationEnabledSetting",
                String::class.java,
                Int::class.java,
                Int::class.java,
                Int::class.java,
                String::class.java
            ).invoke(pm, packageName, newState, 0, targetUserId, callerPackage)
        }.onFailure {
            HLog.e(it)
        }
        return HPackages.isAppDisabled(packageName) == disabled
    }

    fun setComponentEnabled(componentName: ComponentName, enabled: Boolean): Boolean {
        return runCatching {
            val pm = asInterface("android.content.pm.IPackageManager", "package") ?: return false
            val newState = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            pm::class.java.getMethod(
                "setComponentEnabledSetting",
                ComponentName::class.java,
                Int::class.java,
                Int::class.java,
                Int::class.java,
                String::class.java
            ).invoke(pm, componentName, newState, 0, HPackages.myUserId, BuildConfig.APPLICATION_ID)
            true
        }.getOrElse {
            HLog.e(it)
            false
        }
    }

    fun setAppHidden(packageName: String, hidden: Boolean): Boolean {
        HPackages.getApplicationInfoOrNull(packageName) ?: return false
        if (hidden) forceStopApp(packageName)
        return runCatching {
            val pm = asInterface("android.content.pm.IPackageManager", "package") ?: return false
            pm::class.java.getMethod(
                "setApplicationHiddenSettingAsUser", String::class.java, Boolean::class.java, Int::class.java
            ).invoke(pm, packageName, hidden, HPackages.myUserId) as Boolean
        }.getOrElse {
            HLog.e(it)
            false
        }
    }

    fun setAppSuspended(packageName: String, suspended: Boolean): Boolean {
        HPackages.getApplicationInfoOrNull(packageName) ?: return false
        if (HTarget.P) setAppRestricted(packageName, suspended)
        if (suspended) forceStopApp(packageName)
        return runCatching {
            val pm = asInterface("android.content.pm.IPackageManager", "package") ?: return false
            (when {
                HTarget.U -> runCatching {
                    HiddenApiBypass.invoke(
                        pm::class.java,
                        pm,
                        "setPackagesSuspendedAsUser",
                        arrayOf(packageName),
                        suspended,
                        null,
                        null,
                        if (suspended) suspendDialogInfo else null,
                        0,
                        callerPackage,
                        HPackages.myUserId                     ,
                        HPackages.myUserId
                    )
                }.getOrElse {
                    if (it is NoSuchMethodException) setPackagesSuspendedAsUserSinceQ(pm, packageName, suspended)
                    else throw it
                }

                HTarget.Q -> runCatching {
                    setPackagesSuspendedAsUserSinceQ(pm, packageName, suspended)
                }.getOrElse {
                    if (it is NoSuchMethodException) setPackagesSuspendedAsUserSinceP(pm, packageName, suspended)
                    else throw it
                }

                HTarget.P -> setPackagesSuspendedAsUserSinceP(pm, packageName, suspended)

                HTarget.N -> pm::class.java.getMethod(
                    "setPackagesSuspendedAsUser", Array<String>::class.java, Boolean::class.java, Int::class.java
                ).invoke(pm, arrayOf(packageName), suspended, HPackages.myUserId)

                else -> return false
            } as Array<*>).isEmpty()
        }.getOrElse {
            HLog.e(it)
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun setPackagesSuspendedAsUserSinceQ(pm: Any, packageName: String, suspended: Boolean): Any =
        HiddenApiBypass.invoke(
            pm::class.java,
            pm,
            "setPackagesSuspendedAsUser",
            arrayOf(packageName),
            suspended,
            null,
            null,
            if (suspended) suspendDialogInfo else null,
            callerPackage,
            HPackages.myUserId
        )

    @RequiresApi(Build.VERSION_CODES.P)
    private fun setPackagesSuspendedAsUserSinceP(pm: Any, packageName: String, suspended: Boolean): Any =
        HiddenApiBypass.invoke(
            pm::class.java,
            pm,
            "setPackagesSuspendedAsUser",
            arrayOf(packageName),
            suspended,
            null,
            null,
            null                  ,
            callerPackage,
            HPackages.myUserId
        )

    private val suspendDialogInfo: Any
        @RequiresApi(Build.VERSION_CODES.Q) @SuppressLint("PrivateApi") get() = HiddenApiBypass.newInstance(
            Class.forName("android.content.pm.SuspendDialogInfo\$Builder")
        ).let {
            HiddenApiBypass.invoke(it::class.java, it, "setNeutralButtonAction", 1                            )
            HiddenApiBypass.invoke(it::class.java, it, "build")
        }

    @RequiresApi(Build.VERSION_CODES.P)
    fun setAppRestricted(packageName: String, restricted: Boolean): Boolean = runCatching {
        val appops = asInterface("com.android.internal.app.IAppOpsService", Context.APP_OPS_SERVICE) ?: return false
        HiddenApiBypass.invoke(
            appops::class.java,
            appops,
            "setMode",
            HiddenApiBypass.invoke(AppOpsManager::class.java, null, "strOpToOp", "android:run_any_in_background"),
            HPackages.packageUid(packageName),
            packageName,
            if (restricted) AppOpsManager.MODE_IGNORED else AppOpsManager.MODE_ALLOWED
        )
        true
    }.getOrElse {
        HLog.e(it)
        false
    }

    fun uninstallApp(packageName: String): Boolean =
        execute("pm ${if (HPackages.canUninstallNormally(packageName)) "uninstall" else "uninstall --user current"} $packageName").first == 0

    fun reinstallApp(packageName: String): Boolean {
        val appInfo = HPackages.getApplicationInfoOrNull(packageName)
        if (appInfo != null && !appInfo.sourceDir.isNullOrBlank()) {
            val sourceDir = appInfo.sourceDir
            val tmpPath = "/data/local/tmp/${packageName}_recovery.apk"


            val commands = listOf(
                "cp \"$sourceDir\" \"$tmpPath\"",
                "pm install -r -d --user current \"$tmpPath\"",
                "rm \"$tmpPath\""
            )

            if (execute(commands.joinToString(" && ")).first == 0) return true
        }


        return execute("pm install-existing --user current $packageName").first == 0
    }

    fun setLocationEnabled(enabled: Boolean): Boolean {
        return execute("settings put secure location_mode ${if (enabled) 3 else 0}").first == 0 ||
               execute("cmd location set-location-enabled ${if (enabled) "true" else "false"}").first == 0
    }

    fun setDataEnabled(enabled: Boolean): Boolean {
        return execute("svc data ${if (enabled) "enable" else "disable"}").first == 0
    }

    fun setWifiEnabled(enabled: Boolean): Boolean {
        val enableStr = if (enabled) "enable" else "disable"
        val enabledStr = if (enabled) "enabled" else "disabled"
        val trueStr = if (enabled) "true" else "false"
        val valStr = if (enabled) "1" else "0"

        return execute("cmd wifi set-wifi-enabled $enabledStr").first == 0 ||
               execute("cmd wifi set-wifi-enabled $trueStr").first == 0 ||
               execute("svc wifi $enableStr").first == 0 ||
               execute("settings put global wifi_on $valStr").first == 0
    }

    fun setBluetoothEnabled(enabled: Boolean): Boolean {
        val enableStr = if (enabled) "enable" else "disable"
        val valStr = if (enabled) "1" else "0"

        return execute("cmd bluetooth_manager $enableStr").first == 0 ||
               execute("svc bluetooth $enableStr").first == 0 ||
               execute("settings put global bluetooth_on $valStr").first == 0
    }

    fun setHotspotEnabled(enabled: Boolean): Boolean {
        val action = if (enabled) "start" else "stop"
        val enableStr = if (enabled) "enable" else "disable"

        val res1 = execute("cmd tethering $action wifi")
        val res2 = execute("cmd connectivity tethering $action wifi")
        val res3 = execute("svc wifi hotspot $enableStr")
        execute("cmd statusbar click-tile com.android.systemui/.qs.tiles.HotspotTile")

        return res1.first == 0 || res2.first == 0 || res3.first == 0
    }

    fun setEyeShieldEnabled(enabled: Boolean): Boolean {
        val stateVal = if (enabled) "1" else "0"
        val boolVal = if (enabled) "true" else "false"
        val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

        if (isSamsung) {
            execute("settings put system blue_light_filter $stateVal")
            execute("settings put secure blue_light_filter $stateVal")
            execute("settings put system blue_light_filter_opacity 50")
            execute("settings put secure mipo_eye_comfort_shield $stateVal")
            execute("settings put system eye_comfort_shield $stateVal")

            val tileComponents = listOf(
                "com.samsung.android.settings/.display.EyeComfortShieldTile",
                "com.samsung.android.settings/com.samsung.android.settings.display.EyeComfortShieldTile",
                "com.samsung.android.settings/.bixby.routine.EyeComfortShieldTile",
                "com.android.systemui/com.samsung.android.qs.tiles.EyeComfortShieldTile",
                "com.android.systemui/com.samsung.android.settings.display.EyeComfortShieldTile",
                "com.samsung.android.settings/.display.BlueLightFilterTile",
                "com.samsung.android.settings/com.samsung.android.settings.display.BlueLightFilterTile",
                "com.android.systemui/com.samsung.android.qs.tiles.BlueLightFilterTile"
            )
            for (tile in tileComponents) {
                if (execute("cmd statusbar click-tile $tile").first == 0) {
                    return true
                }
            }
            execute("am broadcast -a com.samsung.android.settings.BLUE_LIGHT_FILTER --ez state $enabled")
        }

        val c1 = execute("cmd color_display set-night-display-activated $boolVal").first == 0

        execute("settings put secure night_display_activated $stateVal")
        execute("cmd statusbar click-tile com.android.systemui/.qs.tiles.NightDisplayTile")

        return c1
    }

    fun setBatterySaverEnabled(enabled: Boolean): Boolean {
        return execute("settings put global low_power ${if (enabled) 1 else 0}").first == 0
    }

    fun setSystemDynamicColor(hexColor: String): Boolean {
        val json = "{\"android.theme.customization.system_palette\":\"$hexColor\"}"
        val cmd = "settings put secure theme_customization_overlay_packages '$json'"
        return execute(cmd).first == 0
    }

    fun execute(command: String, root: Boolean = isRoot): Pair<Int, String?> = runCatching {
        if (RootHelper.isRootAvailable()) {
            return RootHelper.execute(command)
        }
        if (!root && !ShizukuHelper.isShizukuGranted()) {
            return 1 to "Shizuku permission not granted or service unavailable"
        }
        val binder = Shizuku.getBinder() ?: return 1 to "Shizuku binder is null"
        val shell = if (root) "su" else "sh"
        IShizukuService.Stub.asInterface(binder).newProcess(arrayOf(shell, "-c", command), null, null)
            .run {
                waitFor() to inputStream.text.ifBlank { errorStream.text }.also { destroy() }
            }
    }.getOrElse {
        if (RootHelper.isRootAvailable()) {
            RootHelper.execute(command)
        } else {
            1 to (it.message ?: it.stackTraceToString())
        }
    }

    private val ParcelFileDescriptor.text
        get() = ParcelFileDescriptor.AutoCloseInputStream(this).use { it.bufferedReader().readText() }
}
