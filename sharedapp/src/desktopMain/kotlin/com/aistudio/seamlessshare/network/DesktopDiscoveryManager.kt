package com.aistudio.seamlessshare.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetAddress
import com.aistudio.seamlessshare.getDesktopIpAddress
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

class DesktopDiscoveryManager {
    private val TAG = "DesktopDiscoveryManager"
    private val SERVICE_TYPE = "_securesh._tcp.local."
    
    private val _discoveredDevices = MutableStateFlow<List<DiscoveryDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveryDevice>> = _discoveredDevices.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    val localDeviceName: String = (System.getenv("COMPUTERNAME") ?: System.getenv("HOSTNAME") ?: "Windows PC") + 
                                  "-" + (1000..9999).random()
    
    private var jmdns: JmDNS? = null
    private var serviceInfo: ServiceInfo? = null
    
    private val serviceListener = object : ServiceListener {
        override fun serviceAdded(event: ServiceEvent?) {
            event?.let { jmdns?.requestServiceInfo(it.type, it.name, 1) }
        }

        override fun serviceRemoved(event: ServiceEvent?) {
            event?.let { removeDevice(it.name) }
        }

        override fun serviceResolved(event: ServiceEvent?) {
            event?.info?.let { info ->
                println("[$TAG] Service resolved: ${info.name}")
                if (info.name != localDeviceName) {
                    val address = info.inet4Addresses.firstOrNull()?.hostAddress 
                                ?: info.hostAddresses.firstOrNull()
                    if (address != null && address != "0.0.0.0") {
                        updateDeviceList(info.name, address, info.port)
                    }
                }
            }
        }
    }

    private fun initJmDNS() {
        if (jmdns == null) {
            try {
                // Determine a non-loopback address to bind to
                val localIp = getDesktopIpAddress()
                val localInet = InetAddress.getByName(localIp)
                // On Windows, JmDNS works better with a proper name and the local IP
                jmdns = JmDNS.create(localInet, localDeviceName)
                println("[$TAG] JmDNS initialized on interface: $localIp as $localDeviceName")
            } catch (e: Exception) {
                println("[$TAG] Failed to init JmDNS: ${e.message}")
            }
        }
    }

    fun registerService(port: Int) {
        initJmDNS()
        try {
            serviceInfo = ServiceInfo.create(SERVICE_TYPE, localDeviceName, port, 0, 0, "SeamlessShare Desktop Service")
            jmdns?.registerService(serviceInfo)
            println("[$TAG] Registered mDNS service: $localDeviceName on port $port")
        } catch (e: Exception) {
            println("[$TAG] Failed to register service: ${e.message}")
        }
    }

    fun unregisterService() {
        try {
            serviceInfo?.let { jmdns?.unregisterService(it) }
            serviceInfo = null
        } catch (e: Exception) {
            println("[$TAG] Failed to unregister service: ${e.message}")
        }
    }

    fun startDiscovery() {
        initJmDNS()
        if (_isDiscovering.value) return
        _discoveredDevices.value = emptyList()
        try {
            jmdns?.addServiceListener(SERVICE_TYPE, serviceListener)
            _isDiscovering.value = true
            println("[$TAG] Started mDNS discovery")
        } catch (e: Exception) {
            println("[$TAG] Failed to start discovery: ${e.message}")
        }
    }

    fun stopDiscovery() {
        try {
            jmdns?.removeServiceListener(SERVICE_TYPE, serviceListener)
            _isDiscovering.value = false
            println("[$TAG] Stopped mDNS discovery")
        } catch (e: Exception) {
            println("[$TAG] Failed to stop discovery: ${e.message}")
        }
    }

    fun clearDevices() {
        _discoveredDevices.value = emptyList()
    }

    private fun updateDeviceList(name: String, ip: String, port: Int) {
        val currentList = _discoveredDevices.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.name == name }
        val updatedDevice = DiscoveryDevice(name, ip, port, System.currentTimeMillis(), true)
        if (existingIndex >= 0) {
            currentList[existingIndex] = updatedDevice
        } else {
            currentList.add(updatedDevice)
        }
        _discoveredDevices.value = currentList
    }

    private fun removeDevice(name: String) {
        val currentList = _discoveredDevices.value.toMutableList()
        currentList.removeAll { it.name == name }
        _discoveredDevices.value = currentList
    }
    
    fun close() {
        stopDiscovery()
        unregisterService()
        try {
            jmdns?.close()
        } catch (_: Exception) {}
        jmdns = null
    }
}
