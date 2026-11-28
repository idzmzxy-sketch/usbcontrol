package id.idzam.usbdroidcontroller

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.flyfishxu.kadb.usb.KadbUsb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : Activity() {
    companion object {
        private const val ACTION_USB_PERMISSION =
            "id.idzam.usbdroidcontroller.USB_PERMISSION"
    }

    private lateinit var usbManager: UsbManager
    private lateinit var status: TextView
    private lateinit var deviceList: LinearLayout
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var selectedDevice: UsbDevice? = null
    private var adbSession: AutoCloseable? = null
    private var receiverRegistered = false

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_USB_PERMISSION) return
            val device = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            }
            val granted = intent.getBooleanExtra(
                UsbManager.EXTRA_PERMISSION_GRANTED, false
            )
            if (granted && device != null) {
                selectedDevice = device
                connectToDevice(device)
            } else {
                setStatus("Izin USB ditolak. Izinkan akses USB lalu coba lagi.")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usbManager = getSystemService(USB_SERVICE) as UsbManager
        buildUi()
        registerUsbReceiver()
        scanDevices()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            setBackgroundColor(0xFF101318.toInt())
        }

        val title = TextView(this).apply {
            text = "USB Droid Controller"
            textSize = 25f
            setTextColor(0xFFFFFFFF.toInt())
        }
        page.addView(title)

        val subtitle = TextView(this).apply {
            text = "Android-to-Android • USB OTG + ADB"
            textSize = 13f
            setTextColor(0xFFB7C0CC.toInt())
            setPadding(0, 6, 0, 20)
        }
        page.addView(subtitle)

        status = TextView(this).apply {
            text = "Menyiapkan USB Host..."
            textSize = 14f
            setTextColor(0xFFE5EAF2.toInt())
            setPadding(14, 14, 14, 14)
            setBackgroundColor(0xFF202833.toInt())
        }
        page.addView(status)

        page.addView(makeButton("Pindai perangkat USB") { scanDevices() })
        page.addView(makeButton("Info perangkat target") { showDeviceInfo() })

        val navTitle = TextView(this).apply {
            text = "Navigasi target"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 22, 0, 8)
        }
        page.addView(navTitle)
        page.addView(makeButton("Home") { sendKey(3) })
        page.addView(makeButton("Back") { sendKey(4) })
        page.addView(makeButton("Recent Apps") { sendKey(187) })
        page.addView(makeButton("Kunci layar") { sendKey(26) })

        val listTitle = TextView(this).apply {
            text = "Perangkat USB terdeteksi"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 22, 0, 8)
        }
        page.addView(listTitle)

        deviceList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        page.addView(deviceList)

        val note = TextView(this).apply {
            text = "Catatan: target harus mengaktifkan USB debugging dan menyetujui dialog RSA. Gunakan hanya pada perangkat milik sendiri atau yang kamu punya izin untuk kelola."
            textSize = 12f
            setTextColor(0xFFB7C0CC.toInt())
            setPadding(0, 24, 0, 10)
        }
        page.addView(note)

        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)
    }

    private fun makeButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }
    }

    private fun registerUsbReceiver() {
        val filter = IntentFilter(ACTION_USB_PERMISSION)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(permissionReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(permissionReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun scanDevices() {
        deviceList.removeAllViews()
        val devices = try {
            KadbUsb.devices(usbManager)
        } catch (e: Exception) {
            setStatus("Gagal memindai USB: ${e.message}")
            return
        }

        if (devices.isEmpty()) {
            setStatus("Tidak ada antarmuka ADB USB. Periksa kabel data, OTG, dan USB debugging pada target.")
            return
        }

        setStatus("${devices.size} perangkat ADB USB ditemukan. Pilih perangkat untuk menghubungkan.")
        devices.forEach { device ->
            val label = buildString {
                append(device.deviceName)
                append("\nVID ${device.vendorId} • PID ${device.productId}")
                if (Build.VERSION.SDK_INT >= 21) {
                    device.productName?.let { append("\n$it") }
                }
            }
            deviceList.addView(makeButton(label) {
                selectedDevice = device
                requestUsbPermission(device)
            })
        }
    }

    private fun requestUsbPermission(device: UsbDevice) {
        if (usbManager.hasPermission(device)) {
            connectToDevice(device)
            return
        }
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(packageName)
        val pending = PendingIntent.getBroadcast(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        usbManager.requestPermission(device, pending)
        setStatus("Menunggu izin akses USB dari Android...")
    }

    private fun connectToDevice(device: UsbDevice) {
        setStatus("Menghubungkan ADB... Jika muncul dialog RSA pada Samsung, pilih Izinkan.")
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val session = KadbUsb.create(this@MainActivity, device)
                    val response = session.shell("getprop ro.product.model")
                    Pair(session, response.output.trim())
                }
                adbSession?.let { runCatching { it.close() } }
                adbSession = result.first
                setStatus("Terhubung melalui ADB USB.\nModel target: ${result.second}")
                showDeviceInfo()
            } catch (e: Exception) {
                setStatus(
                    "Koneksi belum berhasil: ${e.message ?: e.javaClass.simpleName}\n" +
                    "Pastikan USB debugging aktif dan persetujuan RSA diterima."
                )
            }
        }
    }

    private fun showDeviceInfo() {
        runAdb("getprop ro.product.manufacturer; echo MODEL: $(getprop ro.product.model); echo ANDROID: $(getprop ro.build.version.release); echo SDK: $(getprop ro.build.version.sdk)") {
            setStatus("Informasi target:\n$it")
        }
    }

    private fun sendKey(keyCode: Int) {
        runAdb("input keyevent $keyCode") {
            setStatus("Perintah navigasi dikirim. Kode tombol: $keyCode")
        }
    }

    private fun runAdb(command: String, onSuccess: (String) -> Unit) {
        val session = adbSession
        if (session == null) {
            setStatus("Belum terhubung. Pindai dan pilih perangkat USB terlebih dahulu.")
            return
        }
        scope.launch {
            try {
                val output = withContext(Dispatchers.IO) {
                    // The session is created by KadbUsb and kept for this connection.
                    val method = session.javaClass.getMethod("shell", String::class.java)
                    val response = method.invoke(session, command)
                    response.javaClass.getMethod("getOutput").invoke(response) as String
                }
                onSuccess(output.trim())
            } catch (e: Exception) {
                setStatus("Perintah gagal: ${e.message}")
            }
        }
    }

    private fun setStatus(message: String) {
        if (::status.isInitialized) status.text = message
    }

    override fun onDestroy() {
        super.onDestroy()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(permissionReceiver) }
        }
        adbSession?.let { runCatching { it.close() } }
        scope.cancel()
    }
}
