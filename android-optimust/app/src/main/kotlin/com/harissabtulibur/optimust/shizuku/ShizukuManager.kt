package com.harissabtulibur.optimust.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.harissabtulibur.optimust.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

sealed interface ShizukuStatus {
    data object NotInstalled : ShizukuStatus
    data object ServiceNotRunning : ShizukuStatus
    data object PermissionRequired : ShizukuStatus
    data object PermissionDenied : ShizukuStatus
    data object Connecting : ShizukuStatus
    data class Connected(val uid: Int, val modeLabel: String) : ShizukuStatus
    data class Error(val message: String) : ShizukuStatus
}

class ShizukuManager(private val context: Context) {

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val PERMISSION_REQUEST_CODE = 4096
    }

    private val _status = MutableStateFlow<ShizukuStatus>(ShizukuStatus.ServiceNotRunning)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var userService: IOptimustShizukuService? = null

    @Volatile
    private var isBound = false

    private var onBinderDisconnectCallback: ((String) -> Unit)? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, OptimustUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_worker")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = IOptimustShizukuService.Stub.asInterface(service)
            userService = stub
            isBound = stub != null
            if (stub != null) {
                val uid = runCatching { stub.uid }.getOrElse { Shizuku.getUid() }
                val mode = when (uid) {
                    0 -> "Root (UID 0)"
                    2000 -> "ADB / Wireless Debugging (UID 2000)"
                    else -> "UID $uid"
                }
                _status.value = ShizukuStatus.Connected(uid = uid, modeLabel = mode)
            } else {
                _status.value = ShizukuStatus.Error("Binder Shizuku tidak mengembalikan layanan aktif.")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            isBound = false
            refreshState()
            onBinderDisconnectCallback?.invoke("Layanan UserService Shizuku terputus.")
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBound = false
        refreshState()
        onBinderDisconnectCallback?.invoke("Koneksi Binder Shizuku terhenti.")
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == PERMISSION_REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    bindUserService()
                } else {
                    _status.value = ShizukuStatus.PermissionDenied
                }
            }
        }

    fun initialize(onDisconnect: ((String) -> Unit)? = null) {
        onBinderDisconnectCallback = onDisconnect
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshState()
    }

    fun release() {
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        if (isBound) {
            runCatching { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) }
            isBound = false
        }
        userService = null
    }

    fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun refreshState() {
        if (!isShizukuAppInstalled()) {
            _status.value = ShizukuStatus.NotInstalled
            return
        }
        if (!Shizuku.pingBinder()) {
            _status.value = ShizukuStatus.ServiceNotRunning
            return
        }
        val granted = runCatching {
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            _status.value = ShizukuStatus.PermissionRequired
            return
        }

        if (userService != null && isBound) {
            val uid = runCatching { Shizuku.getUid() }.getOrDefault(2000)
            val mode = if (uid == 0) "Root (UID 0)" else "ADB / Wireless Debugging (UID $uid)"
            _status.value = ShizukuStatus.Connected(uid = uid, modeLabel = mode)
        } else {
            bindUserService()
        }
    }

    fun requestPermission() {
        if (!isShizukuAppInstalled()) {
            _status.value = ShizukuStatus.NotInstalled
            return
        }
        if (!Shizuku.pingBinder()) {
            _status.value = ShizukuStatus.ServiceNotRunning
            return
        }
        if (Shizuku.isPreV11()) {
            _status.value = ShizukuStatus.Error("Versi Shizuku terlalu lama (Pre-v11). Perbarui aplikasi Shizuku.")
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            bindUserService()
        } else if (Shizuku.shouldShowRequestPermissionRationale()) {
            _status.value = ShizukuStatus.PermissionDenied
        } else {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }
    }

    fun bindUserService() {
        if (!Shizuku.pingBinder()) {
            _status.value = ShizukuStatus.ServiceNotRunning
            return
        }
        _status.value = ShizukuStatus.Connecting
        runCatching {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        }.onFailure { err ->
            _status.value = ShizukuStatus.Error("Gagal mengikat layanan Shizuku: ${err.localizedMessage ?: "Kesalahan tidak diketahui"}")
        }
    }

    suspend fun forceStopPackage(packageName: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (packageName == BuildConfig.APPLICATION_ID) {
            return@withContext Result.failure(IllegalArgumentException("Optimust tidak menghentikan dirinya sendiri."))
        }
        val service = userService
        if (service == null || !Shizuku.pingBinder()) {
            return@withContext Result.failure(
                IllegalStateException("Shizuku belum terhubung atau izin belum diberikan.")
            )
        }
        runCatching {
            val ok = service.forceStopPackage(packageName, 0)
            if (!ok) {
                throw IllegalStateException(
                    "Sistem menolak force-stop untuk $packageName (mungkin dilindungi SELinux/perizinan shell)."
                )
            }
            true
        }
    }

    suspend fun getPackageMemoryKb(packageName: String): Int? = withContext(Dispatchers.IO) {
        val service = userService ?: return@withContext null
        if (!Shizuku.pingBinder()) return@withContext null
        runCatching {
            val dump = service.getProcessMemorySummary(packageName)
            parseTotalPssKb(dump)
        }.getOrNull()
    }

    internal fun parseTotalPssKb(dumpOutput: String): Int? {
        if (dumpOutput.isBlank()) return null
        val regex = Regex("""TOTAL\s+PSS:\s+(\d+)""", RegexOption.IGNORE_CASE)
        val match = regex.find(dumpOutput) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }
}
