package com.erhanyaman.erhanadmin

import org.junit.Assert.assertEquals
import org.junit.Test

class StoreTest {
    @Test fun roundTrip() {
        val c = Store.DEFAULT.copy(whatsapp = "0532 123 45 67")
        val back = Store.parse(Store.toJson(c))
        assertEquals("905321234567", back.whatsapp)
        assertEquals(listOf("250 TL", "800 TL", "8.000 TL"), back.plans.map { it.price })
        assertEquals(Store.DEFAULT, Store.parse(""))
    }
}

class DeviceBindTest {
    @Test fun bindAndSounds() {
        var t = Registry.addKey("", "abc", "yillik", "n")
        t = Registry.bindDevice(t, "abc", "dev1", "Ali", "Seri")
        assertEquals("DEV1", Registry.keys(t).single().device)
        assertEquals(t, Registry.bindDevice(t, "abc", "dev2", "", "Seri")) // ilk cihaz kalir
        t = Registry.bindDevice(t, "new", "dev3", "", "Kart")
        assertEquals(2, Registry.keys(t).size)
        var s = Registry.addSound("", "y_davul_1", "deli", "Davul", "sounds/y_davul_1.mp3", 1000)
        assertEquals("Davul", Registry.sounds(s).single().label)
        s = Registry.removeSound(s, "y_davul_1"); assertEquals(0, Registry.sounds(s).size)
        val signed = org.json.JSONObject(Push.sign(ByteArray(32), "i", 1, "t", "b", "", "DEV1", "SARI-K"))
        assertEquals("SARI-K", signed.getString("key"))
        assertEquals("dayi", Crypto.CHIPS.last())
    }
}
