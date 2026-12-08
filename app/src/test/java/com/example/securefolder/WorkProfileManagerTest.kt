package com.example.securefolder

import com.example.securefolder.workprofile.SafeSpaceDeviceAdminReceiver
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkProfileManagerTest {

    @Test
    fun testAdminReceiverClassName() {
        val receiverClassName = SafeSpaceDeviceAdminReceiver::class.java.name
        assertEquals("com.example.securefolder.workprofile.SafeSpaceDeviceAdminReceiver", receiverClassName)
    }
}
