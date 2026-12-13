package com.harissabtulibur.optimust.shizuku

import android.content.Context
import android.os.Build
import android.os.IBinder
import android.os.Process
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.SystemServiceHelper
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's privileged UserService process (ADB UID 2000 or Root UID 0).
 * Only performs explicit, user-approved actions permitted by Android/Shizuku privileges.
 */
class OptimustUserService : IOptimustShizukuService.Stub {

    @Suppress("unused")
    constructor(context: Context?) {
        exemptHiddenApis()
    }

    @Suppress("unused")
    constructor() {
        exemptHiddenApis()
    }

    private fun exemptHiddenApis() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("L") }
        }
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun forceStopPackage(packageName: String, userId: Int): Boolean {
        if (packageName.isBlank()) return false
        exemptHiddenApis()

        // Try IActivityManager.forceStopPackage via SystemServiceHelper first
        val binderResult = runCatching {
            val rawBinder: IBinder = SystemServiceHelper.getSystemService("activity")
                ?: return@runCatching false
            val stubClass = Class.forName("android.app.IActivityManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val activityManager = asInterface.invoke(null, rawBinder) ?: return@runCatching false
            val amInterface = Class.forName("android.app.IActivityManager")
            val method = amInterface.getMethod(
                "forceStopPackage",
                String::class.java,
                Int::class.javaPrimitiveType
            )
            method.invoke(activityManager, packageName, userId)
            true
        }

        if (binderResult.getOrDefault(false)) {
            return true
        }

        // Safe fallback via shell `am force-stop` inside Shizuku shell/root context
        return runCatching {
            val process = ProcessBuilder("am", "force-stop", packageName)
                .redirectErrorStream(true)
                .start()
            val exit = process.waitFor()
            exit == 0
        }.getOrDefault(false)
    }

    override fun getProcessMemorySummary(packageName: String): String {
        if (packageName.isBlank()) return ""
        return runCatching {
            val process = ProcessBuilder("dumpsys", "meminfo", packageName)
                .redirectErrorStream(true)
                .start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val lines = buildList {
                var line = reader.readLine()
                var count = 0
                while (line != null && count < 120) {
                    add(line)
                    count++
                    line = reader.readLine()
                }
            }
            process.waitFor()
            lines.joinToString("\n")
        }.getOrDefault("")
    }
}
