package com.erhanyaman.sari

import com.erhanyaman.sari.data.StoreConfig
import com.erhanyaman.sari.data.Weather
import com.erhanyaman.sari.live.ToolBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherStoreTest {
    private val sample = """{"current":{"time":"2026-12-16T10:00","temperature_2m":8.4,"apparent_temperature":5.1,"relative_humidity_2m":80,"weather_code":61,"wind_speed_10m":14.2,"wind_gusts_10m":30},
      "hourly":{"time":["2026-12-16T09:00","2026-12-16T10:00","2026-12-16T11:00","2026-12-16T12:00"],"temperature_2m":[8,8.4,9,10],"weather_code":[61,61,95,3],
        "precipitation":[0.5,1,9.5,0],"precipitation_probability":[60,70,90,10],"wind_gusts_10m":[20,30,72,20]},
      "daily":{"time":["2026-12-16","2026-12-17"],"weather_code":[95,3],"temperature_2m_max":[11,9],"temperature_2m_min":[4,2],"precipitation_probability_max":[90,10],"precipitation_sum":[12,0],"wind_gusts_10m_max":[72,20]}}"""

    @Test fun parsesAndWarns() {
        val r = Weather.parse(sample, "Kadıköy, İstanbul")
        assertEquals(3, r.hours.size) // gecmis saat atlanir
        val keys = r.alerts.map { it.key }
        assertTrue(keys.containsAll(listOf("firtina", "saganak", "ruzgar")))
        val t = Weather.toolText(r, "simdi")
        assertTrue(t.startsWith("Kadıköy, İstanbul: şu an 8°C, hafif yağmurlu"))
        assertTrue(t.contains("UYARI"))
        assertTrue(Weather.toolText(r, "yarin").contains("Yarın kapalı"))
        assertTrue(Weather.url(41.0123, 29.0567).contains("latitude=41.01&longitude=29.06"))
    }

    @Test fun calmWeatherNoAlert() {
        val calm = Weather.alertsFor(listOf(Weather.Hour("2026-12-16T10:00", 20.0, 1, 0.0, 0, 15.0)))
        assertTrue(calm.isEmpty())
    }

    @Test fun storeDefaultsAndNumbers() {
        val d = StoreConfig.parse("")
        assertEquals(listOf("250 TL", "800 TL", "8.000 TL"), d.plans.map { it.price })
        assertEquals("", d.whatsapp)
        assertEquals("905321234567", StoreConfig.digits("0532 123 45 67"))
        assertEquals("905321234567", StoreConfig.digits("+90 (532) 123 45 67"))
        val c = StoreConfig.parse("""{"whatsapp":"05321234567","plans":[{"id":"x","name":"Aylık","price":"900 TL","desc":""}]}""")
        assertEquals("905321234567", c.whatsapp)
        assertEquals("900 TL", c.plans.single().price)
        assertTrue(StoreConfig.waLink(c.whatsapp, "Merhaba EROAİ").startsWith("https://wa.me/905321234567?text=Merhaba%20EROA"))
    }

    @Test fun voicePagesAndSettings() {
        assertEquals("page:weather", ToolBox.PAGES["hava_durumu"])
        assertEquals("page:store", ToolBox.PAGES["premium"])
        assertTrue("hava_uyarilari" in ToolBox.SETTING_KEYS && "hizli_cevap" in ToolBox.SETTING_KEYS)
    }
}
