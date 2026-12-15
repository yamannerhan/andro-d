package com.erhanyaman.sari.premium

import com.erhanyaman.sari.license.LicenseEngine
import com.erhanyaman.sari.live.Chip

/**
 * Premium uyelik = SERIAL lisans sisteminin Pro/Sinirsiz katmani (haftalik, yillik, sinirsiz).
 * Dogrulama sunucu tarafinda yapilir: anahtar Ed25519 ile imzalidir ve GitHub'daki licenses.json kayit defterinde
 * "active" olmalidir (iptal edilen anahtar telefonda da gecersiz olur). Google Play Billing ancak uygulama
 * Google Play'de yayinlaninca kullanilabilir; o zamana kadar uyelik bu sistemle yonetilir.
 */
object PremiumRules {
    val PREMIUM_PLANS = setOf("haftalik", "yillik", "sinirsiz")
    fun isPremium(s: LicenseEngine.Status): Boolean = s.valid && s.plan in PREMIUM_PLANS
    fun canUse(chip: Chip, s: LicenseEngine.Status): Boolean = !chip.exclusive && (!chip.premium || isPremium(s))
}
