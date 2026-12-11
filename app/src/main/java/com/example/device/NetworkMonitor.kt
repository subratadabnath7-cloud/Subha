package com.example.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.JarvisRoomDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "NetworkMonitor"

class NetworkMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val database = JarvisRoomDatabase.getInstance(context)

    private val _isConnected = MutableStateFlow(checkInitialConnectivity())
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            _isConnected.value = true
            Log.d(TAG, "Network connection established")
        }

        override fun onLost(network: Network) {
            super.onLost(network)
            _isConnected.value = false
            Log.w(TAG, "Network connection lost. Offline neural fallback engaged.")
        }
    }

    init {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering network callback: ${e.message}")
        }
    }

    private fun checkInitialConnectivity(): Boolean {
        return try {
            val active = connectivityManager?.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getLaunchGreeting(): String {
        val prefDao = database.userPreferenceDao()
        val lang = prefDao.getPreference("preferred_language") ?: "en"
        val userName = prefDao.getPreference("user_name") ?: "Subrata Nath"
        val online = _isConnected.value

        return if (online) {
            when (lang) {
                "hi" -> "नमस्ते ${userName} जी! जार्विस ऑनलाइन है। धरमनगर, त्रिपुरा न्यूरल कोर सक्रिय है।"
                "bn" -> "স্বাগতম ${userName} মহাশয়! জার্ভিস অনলাইন। ধর্মনগর ত্রিপুরার নিউরাল কোর প্রস্তুত।"
                else -> "Greetings, $userName! JARVIS online. Neural core linked to Dharmanagar, Tripura."
            }
        } else {
            when (lang) {
                "hi" -> "नमस्ते ${userName} जी! इंटरनेट उपलब्ध नहीं है। जार्विस ऑफलाइन रूम रिपॉजिटरी सक्रिय है।"
                "bn" -> "স্বাগতম ${userName}! কোনো ইন্টারনেট নেই। জার্ভিস অফলাইন রুম কোর প্রস্তুত।"
                else -> "Welcome back, $userName. Internet disconnected. Offline Room Core active for voice & device controls."
            }
        }
    }

    fun cleanup() {
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {}
    }
}
