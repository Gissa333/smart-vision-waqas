// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.smartvision

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import java.util.UUID

/**
 * ربط مقياس حرارة بلوتوث قياسي (Bluetooth Health Thermometer Profile):
 * خدمة 0x1809 وخاصية قياس الحرارة 0x2A1C. هذه الطريقة الحقيقية الوحيدة
 * لقياس حرارة الجسم بالهاتف، إذ كاميرته العادية لا تقيس الحرارة.
 */
@SuppressLint("MissingPermission")
class BleThermometer(private val ctx: Context) {
    companion object {
        val SERVICE: UUID = UUID.fromString("00001809-0000-1000-8000-00805f9b34fb")
        val MEASUREMENT: UUID = UUID.fromString("00002a1c-0000-1000-8000-00805f9b34fb")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    var onStatus: (String) -> Unit = {}
    var onTemperature: (Double) -> Unit = {}
    private var gatt: BluetoothGatt? = null
    private var scanning = false

    private val adapter: BluetoothAdapter?
        get() = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun isBluetoothOn(): Boolean = adapter?.isEnabled == true

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            stopScan()
            val name = try { result.device.name } catch (e: SecurityException) { null }
            onStatus("وُجد مقياس حرارة${if (name != null) ": $name" else ""} — جارٍ الاتصال…")
            connect(result.device)
        }
        override fun onScanFailed(errorCode: Int) {
            scanning = false
            onStatus("فشل بحث البلوتوث (رمز $errorCode). تأكد من تشغيل البلوتوث وقرب المقياس.")
        }
    }

    fun startScan() {
        val ad = adapter
        if (ad == null || !ad.isEnabled) {
            onStatus("البلوتوث غير مفعّل. فعّله ثم حاول مجددًا."); return
        }
        val scanner = ad.bluetoothLeScanner
        if (scanner == null) { onStatus("جهازك لا يدعم بلوتوث منخفض الطاقة."); return }
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE)).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanning = true
        onStatus("جارٍ البحث عن مقياس حرارة بلوتوث قريب… شغّل المقياس وقرّبه من الهاتف.")
        try {
            scanner.startScan(listOf(filter), settings, scanCallback)
        } catch (e: SecurityException) {
            scanning = false
            onStatus("يلزم إذن البلوتوث للبحث عن المقياس.")
        }
    }

    fun stopScan() {
        if (!scanning) return
        scanning = false
        try { adapter?.bluetoothLeScanner?.stopScan(scanCallback) } catch (e: Exception) { }
    }

    private fun connect(device: BluetoothDevice) {
        gatt?.close()
        gatt = device.connectGatt(ctx, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    onStatus("اتصل بالمقياس — بانتظار القراءة…")
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    onStatus("انقطع الاتصال بالمقياس.")
                }
            }
            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val ch = g.getService(SERVICE)?.getCharacteristic(MEASUREMENT)
                if (ch == null) {
                    onStatus("هذا الجهاز لا يقدّم خدمة قياس الحرارة القياسية."); return
                }
                g.setCharacteristicNotification(ch, true)
                val desc = ch.getDescriptor(CCCD)
                if (desc != null) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_INDICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        desc.value = BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                        @Suppress("DEPRECATION") g.writeDescriptor(desc)
                    }
                }
                onStatus("جاهز — قِس الحرارة بالمقياس وستصل القراءة هنا تلقائيًا.")
            }
            @Deprecated("deprecated in API 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION") handle(ch.value)
            }
            override fun onCharacteristicChanged(
                g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray
            ) { handle(value) }
            private fun handle(value: ByteArray?) {
                if (value == null) return
                val temp = TempLogic.parseBleTemperature(value)
                if (temp != null) onTemperature(temp)
                else onStatus("وصلت قراءة بصيغة غير مفهومة من المقياس.")
            }
        })
    }

    fun close() { stopScan(); gatt?.close(); gatt = null }
}
