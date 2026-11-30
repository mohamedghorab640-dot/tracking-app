package com.mohamed.tracking.ui

import android.app.Application
import android.content.Context
import android.location.LocationListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mohamed.tracking.data.AppDatabase
import com.mohamed.tracking.data.CirclePerson
import com.mohamed.tracking.data.LocationPoint
import com.mohamed.tracking.location.LatLng
import com.mohamed.tracking.location.LocationHelper
import com.mohamed.tracking.location.LocationSharingService
import com.mohamed.tracking.location.SharingState
import com.mohamed.tracking.sharing.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrackingViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDatabase.get(application).trackingDao()
    private val prefs = application.getSharedPreferences("tracking_prefs", Context.MODE_PRIVATE)

    /** People in my circle, from Room. */
    val people: StateFlow<List<CirclePerson>> = dao.getAllPeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Location history, newest first, from Room. */
    val history: StateFlow<List<LocationPoint>> = dao.getAllPoints()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isSharing: StateFlow<Boolean> = SharingState.isSharing
    val currentLocation: StateFlow<LatLng?> = SharingState.currentLocation
    val address: StateFlow<String?> = SharingState.address
    val lastUpdateTime: StateFlow<Long?> = SharingState.lastUpdateTime

    private var previewListener: LocationListener? = null

    /** Has the user dismissed the consent intro card? */
    var introSeen: Boolean
        get() = prefs.getBoolean("intro_seen", false)
        private set(value) { prefs.edit().putBoolean("intro_seen", value).apply() }

    fun dismissIntro() {
        introSeen = true
    }

    fun hasLocationPermission(): Boolean =
        LocationHelper.hasLocationPermission(getApplication())

    /** Show my own location on the map even when sharing is OFF (preview only, not saved). */
    fun startPreview() {
        if (!hasLocationPermission()) return
        if (SharingState.isSharing.value) return
        if (previewListener != null) return
        LocationHelper.lastKnownLocation(getApplication())?.let {
            SharingState.updateLocation(it)
        }
        previewListener = LocationHelper.requestUpdates(
            context = getApplication(),
            minTimeMs = 10_000L,
            minDistanceM = 10f
        ) { latLng ->
            viewModelScope.launch(Dispatchers.IO) {
                val addr = runCatching {
                    LocationHelper.reverseGeocode(getApplication(), latLng)
                }.getOrNull()
                SharingState.updateLocation(latLng, addr)
            }
        }
    }

    fun stopPreview() {
        LocationHelper.removeUpdates(getApplication(), previewListener)
        previewListener = null
    }

    /** Start sharing: foreground service takes over location updates. */
    fun startSharing() {
        if (!hasLocationPermission()) return
        stopPreview()
        LocationSharingService.start(getApplication())
    }

    /** Stop sharing immediately: service stops, notification disappears. */
    fun stopSharing() {
        LocationSharingService.stop(getApplication())
        SharingState.setSharing(false)
        // Resume preview so the map still shows my position.
        startPreview()
    }

    fun shareMyLocation(personName: String? = null): Boolean {
        val location = SharingState.currentLocation.value ?: return false
        ShareHelper.shareMyLocation(getApplication(), location, personName)
        return true
    }

    fun addPerson(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertPerson(CirclePerson(name = clean))
        }
    }

    fun deletePerson(person: CirclePerson) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deletePerson(person)
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearHistory()
        }
    }

    override fun onCleared() {
        stopPreview()
        super.onCleared()
    }
}
