package com.harrykeen.surf

import android.util.Log
import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.shared.LightServerData
import kotlinx.coroutines.flow.StateFlow

/**
 * Satisfies the SDK's @EntryPoint contract. Screen-driven tools use this only
 * for logging; wire onPushNotification if the tool receives pushes.
 */
@EntryPoint
object ToolEntryPoint : LightEntryPoint {
    override suspend fun onToolCreate(serverData: StateFlow<LightServerData?>) {
        serverData.collect {
            Log.d("Surf", "LightOS registration data: $it")
        }
    }

    override suspend fun onPushNotification(data: ByteArray) {
        // No push notifications yet.
    }
}
