package com.erhanyaman.erhanadmin

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningTest {
    @Test fun mergeKeepsOpeningWhenStoreSaved() {
        val old = """{"whatsapp":"90","opening":{"on":true,"items":[]}}"""
        val merged = Store.merge(old, Store.toJson(Store.DEFAULT.copy(whatsapp = "05369585490")))
        val o = JSONObject(merged)
        assertTrue(o.has("opening")); assertEquals("905369585490", o.getString("whatsapp"))
    }

    @Test fun openingRoundTrip() {
        val op = Store.Opening(true, Store.OCCASIONS.take(2))
        val back = Store.parseOpening(JSONObject().put("opening", Store.openingJson(op)).toString())
        assertEquals(2, back.items.size); assertEquals("builtin:noel", back.items[0].music)
        assertTrue(Store.validDate("12-24")); assertTrue(Store.validDate("2027-03-09")); assertFalse(Store.validDate("24 Aralık"))
    }
}
