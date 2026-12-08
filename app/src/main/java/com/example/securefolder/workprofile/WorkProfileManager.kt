package com.example.securefolder.workprofile

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

data class ProfileAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isHidden: Boolean
)

class WorkProfileManager(private val context: Context) {

    val adminComponent: ComponentName
        get() = ComponentName(context, SafeSpaceDeviceAdminReceiver::class.java)

    private val dpm: DevicePolicyManager?
        get() = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    fun isProvisioningAllowed(): Boolean {
        return dpm?.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE) ?: false
    }

    fun isProfileOwner(): Boolean {
        return dpm?.isProfileOwnerApp(context.packageName) ?: false
    }

    fun createProvisioningIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, adminComponent)
        }
    }

    fun enableSystemApp(packageName: String): Boolean {
        val policyManager = dpm ?: return false
        return try {
            policyManager.enableSystemApp(adminComponent, packageName)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun setApplicationHidden(packageName: String, isHidden: Boolean): Boolean {
        val policyManager = dpm ?: return false
        return try {
            policyManager.setApplicationHidden(adminComponent, packageName, isHidden)
        } catch (_: Exception) {
            false
        }
    }

    fun isApplicationHidden(packageName: String): Boolean {
        val policyManager = dpm ?: return false
        return try {
            policyManager.isApplicationHidden(adminComponent, packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun lockProfile() {
        dpm?.lockNow()
    }

    fun removeWorkProfile(): Boolean {
        val policyManager = dpm ?: return false
        return try {
            if (isProfileOwner()) {
                policyManager.wipeData(0)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun getInstalledApps(): List<ProfileAppInfo> {
        val pm = context.packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val result = mutableListOf<ProfileAppInfo>()

        for (app in apps) {
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val appName = pm.getApplicationLabel(app).toString()
            val isHidden = isApplicationHidden(app.packageName)

            result.add(
                ProfileAppInfo(
                    packageName = app.packageName,
                    appName = appName,
                    isSystemApp = isSystem,
                    isHidden = isHidden
                )
            )
        }

        return result.sortedBy { it.appName.lowercase() }
    }
}
