package com.example.securefolder.workprofile

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class SafeSpaceDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return
        val adminComponent = ComponentName(context, SafeSpaceDeviceAdminReceiver::class.java)

        try {
            // Enable the managed profile upon provisioning completion
            dpm.setProfileName(adminComponent, "SafeSpace Work Profile")
            dpm.setProfileEnabled(adminComponent)
        } catch (_: Exception) {
            // Exceptions caught cleanly
        }
    }
}
