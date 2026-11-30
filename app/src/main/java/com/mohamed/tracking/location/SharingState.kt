package com.mohamed.tracking.location

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Simple location holder shared by the service and the UI in the same process. */
data class LatLng(val latitude: Double, val longitude: Double)

/** Single source of truth for "is sharing on?" and the latest location. */
object SharingState {
    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _currentLocation = MutableStateFlow<LatLng?>(null)
    val currentLocation: StateFlow<LatLng?> = _currentLocation.asStateFlow()

    private val _address = MutableStateFlow<String?>(null)
    val address: StateFlow<String?> = _address.asStateFlow()

    private val _lastUpdateTime = MutableStateFlow<Long?>(null)
    val lastUpdateTime: StateFlow<Long?> = _lastUpdateTime.asStateFlow()

    fun setSharing(on: Boolean) {
        _isSharing.value = on
    }

    fun updateLocation(location: LatLng, address: String? = null) {
        _currentLocation.value = location
        if (address != null) _address.value = address
        _lastUpdateTime.value = System.currentTimeMillis()
    }
}
