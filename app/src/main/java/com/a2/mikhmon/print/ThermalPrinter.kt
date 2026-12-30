package com.a2.mikhmon.print

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.UUID

/**
 * Sends ESC/POS bytes to a paired Bluetooth thermal printer over the standard
 * serial port profile. No vendor app, no cloud.
 */
object ThermalPrinter {

    private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasPermission(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun isBluetoothOn(ctx: Context): Boolean {
        if (!hasPermission(ctx)) return false
        val mgr = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return false
        return mgr.adapter?.isEnabled == true
    }

    fun bondedPrinters(ctx: Context): List<BluetoothDevice> {
        if (!hasPermission(ctx)) return emptyList()
        val mgr = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter: BluetoothAdapter = mgr.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices?.toList().orEmpty().sortedBy { it.name ?: it.address }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /** Blocking write; call it off the main thread. */
    fun print(device: BluetoothDevice, data: ByteArray): Result<Unit> {
        var socket: BluetoothSocket? = null
        return try {
            socket = device.createRfcommSocketToServiceRecord(SPP)
            socket.connect()
            val out = socket.outputStream
            out.write(data)
            out.flush()
            Thread.sleep(400)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }
}
