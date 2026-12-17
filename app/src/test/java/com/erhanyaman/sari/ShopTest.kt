package com.erhanyaman.sari

import com.erhanyaman.sari.shop.Costumes
import com.erhanyaman.sari.shop.Level
import com.erhanyaman.sari.shop.Shop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopTest {
    @Test fun catalog() {
        assertEquals(Shop.ITEMS.size, Shop.ITEMS.map { it.id }.toSet().size)
        assertTrue(Shop.itemsFor("dede", Shop.Kind.KOSTUM).any { it.onlyChip == "dede" })
        assertTrue(Shop.itemsFor("dede", Shop.Kind.KOSTUM).none { it.onlyChip == "deli" })
        Shop.CHESTS.forEach { assertEquals(100, it.odds.values.sum()) }
        Shop.ITEMS.filter { it.kind == Shop.Kind.SES }.forEach { assertNotNull(it.id, Costumes.entrySound(it.look)) }
        assertEquals(3, Shop.SOON.size)
    }

    @Test fun wallet() {
        val w = Shop.Wallet(500, listOf(Shop.Purchase("k_tac", "dede", 900, 1)), bonus = 600)
        assertEquals(200, w.balance); assertTrue(w.owns("dede", "k_tac"))
        assertEquals(0, Shop.Wallet(100, listOf(Shop.Purchase("x", "y", 500, 1))).balance)
    }

    @Test fun levels() {
        assertEquals(1, Level.levelOf(0)); assertEquals(2, Level.levelOf(50)); assertEquals(3, Level.levelOf(200)); assertEquals(200, Level.need(3))
    }
}
