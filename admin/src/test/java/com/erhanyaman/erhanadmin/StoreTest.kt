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
