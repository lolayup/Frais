package com.khaled.frais.features.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaled.frais.FraisApp
import com.khaled.frais.app.AppInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class ActiveAppViewModel : ViewModel() {

    private val repository = ActiveAppRepository(FraisApp.app)
    
    private val _activeApps = MutableStateFlow<List<ActiveApp>>(emptyList())
    val activeApps = _activeApps.asStateFlow()

    private var isMonitoring = false
    private var lastAllApps: List<AppInfo>? = null

    fun startMonitoring(allApps: List<AppInfo>) {
        lastAllApps = allApps
        if (isMonitoring) return
        isMonitoring = true
        
        viewModelScope.launch {
            while (isMonitoring) {
                refreshInternal()
                delay(2000.milliseconds) // Improved refresh rate
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            refreshInternal()
        }
    }

    private suspend fun refreshInternal() {
        lastAllApps?.let { allApps ->
            _activeApps.value = repository.getActiveApps(allApps)
        }
    }

    fun stopMonitoring() {
        isMonitoring = false
    }

    fun removeAppLocally(packageName: String) {
        _activeApps.value = _activeApps.value.filter { it.appInfo.packageName != packageName }
    }

    override fun onCleared() {
        super.onCleared()
        stopMonitoring()
    }
}
