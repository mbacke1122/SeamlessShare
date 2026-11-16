package com.aistudio.seamlessshare.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetAddress

class DiscoveryManager(private val context: Context) {

    private val TAG = "DiscoveryManager"
    private val SERVICE_TYPE = "_securesh._tcp" // Standard service type for NSD
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredDevices = MutableStateFlow<List<DiscoveryDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveryDevice>> = _discoveredDevices.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _isRegistered = MutableStateFlow(false)
    val isRegistered: StateFlow<Boolean> = _isRegistered.asStateFlow()

    val localDeviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    // Clean list of discovered devices
    fun clearDevices() {
        _discoveredDevices.value = emptyList()
    }

    // Register local receiver service so others can discover us
    fun registerService(port: Int) {
        if (_isRegistered.value) return

        val serviceInfo = NsdServiceInfo().apply {
            serviceName = localDeviceName
            serviceType = SERVICE_TYPE
            setPort(port)
            // Permet aux autres appareils d'afficher la bonne icône (téléphone / ordinateur).
            setAttribute("platform", "android")
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(NsdServiceInfo: NsdServiceInfo) {
                Log.d(TAG, "Service registered: ${NsdServiceInfo.serviceName}")
                _isRegistered.value = true
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Registration failed: $errorCode")
                _isRegistered.value = false
            }

            override fun onServiceUnregistered(arg0: NsdServiceInfo) {
                Log.d(TAG, "Service unregistered: ${arg0.serviceName}")
                _isRegistered.value = false
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Unregistration failed: $errorCode")
            }
        }

        try {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering NSD: ${e.message}")
        }
    }

    fun unregisterService() {
        registrationListener?.let {
            try {
                nsdManager.unregisterService(it)
            } catch (e: Exception) {
                Log.e(TAG, "Error unregistering service: ${e.message}")
            }
            registrationListener = null
        }
        _isRegistered.value = false
    }

    // Browse/discover other receivers
    fun startDiscovery() {
        if (_isDiscovering.value) return
        _discoveredDevices.value = emptyList()

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "Discovery start failed: $errorCode")
                stopDiscovery()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "Discovery stop failed: $errorCode")
                nsdManager.stopServiceDiscovery(this)
            }

            override fun onDiscoveryStarted(serviceType: String) {
                Log.d(TAG, "Discovery started")
                _isDiscovering.value = true
            }

            override fun onDiscoveryStopped(serviceType: String) {
                Log.d(TAG, "Discovery stopped")
                _isDiscovering.value = false
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Service found: ${serviceInfo.serviceName} (${serviceInfo.serviceType})")
                
                // On accepte à la fois le type pur et le type avec .local. (cas JmDNS)
                val isOurService = serviceInfo.serviceType.contains("securesh")
                
                if (isOurService && serviceInfo.serviceName != localDeviceName) {
                    println("[Discovery] Resolving service: ${serviceInfo.serviceName}")
                    nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                            Log.e(TAG, "Resolve failed: $errorCode for ${serviceInfo.serviceName}")
                            // Retry once if it's a timeout
                            if (errorCode == NsdManager.FAILURE_ALREADY_ACTIVE) {
                                // Busy, ignore
                            }
                        }

                        override fun onServiceResolved(resolvedServiceInfo: NsdServiceInfo) {
                            Log.d(TAG, "Resolve Succeeded: ${resolvedServiceInfo.serviceName} at ${resolvedServiceInfo.host.hostAddress}")
                            val name = resolvedServiceInfo.serviceName
                            val hostAddress = resolvedServiceInfo.host.hostAddress ?: ""
                            val port = resolvedServiceInfo.port
                            val platform = resolvedServiceInfo.attributes["platform"]?.toString(Charsets.UTF_8)

                            if (hostAddress.isNotEmpty()) {
                                updateDeviceList(name, hostAddress, port, platform)
                            }
                        }
                    })
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Service lost: ${serviceInfo.serviceName}")
                removeDevice(serviceInfo.serviceName)
            }
        }

        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error starting discovery: ${e.message}")
            _isDiscovering.value = false
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try {
                nsdManager.stopServiceDiscovery(it)
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping discovery: ${e.message}")
            }
            discoveryListener = null
        }
        _isDiscovering.value = false
    }

    private fun updateDeviceList(name: String, ip: String, port: Int, platform: String?) {
        val currentList = _discoveredDevices.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.name == name }
        
        val updatedDevice = DiscoveryDevice(name, ip, port, platform = platform)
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
}
