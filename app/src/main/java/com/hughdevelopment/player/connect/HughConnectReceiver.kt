package com.hughdevelopment.player.connect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * BroadcastReceiver for receiving asynchronous events or commands from NIGHT//CITY.
 */
class HughConnectReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        Log.i(TAG, "HughConnectReceiver received action: $action")

        val payloadJson = intent.getStringExtra(HughConnectContract.EXTRA_PAYLOAD_JSON) ?: return

        val parsed = HughConnectContract.Message.parseAndValidate(payloadJson, context.packageName)
        if (parsed.isFailure) {
            Log.e(TAG, "Rejected broadcast payload: ${parsed.exceptionOrNull()?.message}")
            return
        }

        val message = parsed.getOrThrow()

        if (!HughSecurityManager.isPackageAuthorized(context, message.sender)) {
            Log.e(TAG, "Rejected broadcast: sender ${message.sender} is not an authorized/signed ecosystem package")
            return
        }

        val isApi34Plus = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val senderUid = if (isApi34Plus && sentFromUid >= 0) {
            sentFromUid
        } else {
            android.os.Binder.getCallingUid()
        }
        val callingPkg = HughSecurityManager.validateCallingPackage(context, senderUid)
        if (callingPkg == null) {
            Log.e(TAG, "Rejected broadcast: caller UID $senderUid failed package/signature validation")
            return
        }
        if (senderUid != android.os.Process.myUid() && callingPkg != message.sender) {
            Log.e(TAG, "Rejected broadcast: sender spoofing detected (declared=${message.sender}, actual=$callingPkg)")
            return
        }
        if (isApi34Plus && sentFromPackage != null && sentFromPackage != message.sender) {
            Log.e(TAG, "Rejected broadcast: sentFromPackage ($sentFromPackage) does not match message.sender (${message.sender})")
            return
        }

        Log.i(TAG, "Received message from ${message.sender}: action=${message.action}, type=${message.type}")

        when (message.action) {
            HughConnectContract.ACTION_PLAYBACK_CONTROL -> {
                val cmd = message.payload.optString("command")
                val trackId = if (message.payload.has("track_id")) message.payload.optLong("track_id") else null
                HughConnectDispatcher.notifyPlaybackRequested(context, cmd, trackId)
            }
        }
    }

    companion object {
        const val TAG = "HughConnectReceiver"
    }
}
