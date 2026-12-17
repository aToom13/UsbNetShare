package com.atom13.usbnetshare

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbNetworkTest {
    @Test fun recognizesUsbFunctions() {
        for (name in listOf("rndis0", "usb0", "ncm1")) assertTrue(name, isUsbNetwork(name))
    }

    @Test fun excludesOtherTethers() {
        for (name in listOf("wlan0", "ap0", "bt-pan", "eth0", "")) assertFalse(name, isUsbNetwork(name))
    }
}
