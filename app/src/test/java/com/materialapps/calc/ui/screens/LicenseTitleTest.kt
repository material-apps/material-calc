package com.materialapps.calc.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LicenseTitleTest {

    @Test
    fun mapsBundledLicenseAssets() {
        assertEquals("apache", licenseTitleKey("Apache-2.0.txt"))
        assertEquals("cc_by", licenseTitleKey("CC-BY-4.0.txt"))
        assertEquals("gpl", licenseTitleKey("GPL-3.0.txt"))
        assertEquals("mit", licenseTitleKey("MIT.txt"))
        assertEquals("ofl", licenseTitleKey("OFL-1.1.txt"))
        assertEquals("third_party_notices", licenseTitleKey("THIRD-PARTY-NOTICES.txt"))
    }

    @Test
    fun unknownFileHasNoTitleKey() {
        assertNull(licenseTitleKey("custom-license.txt"))
        assertNull(licenseTitleKey("GPL-3.0"))
    }

    @Test
    fun fallbackTitleDropsExtensionAndSeparators() {
        assertEquals("custom license", licenseFallbackTitle("custom-license.txt"))
        assertEquals("extra notice", licenseFallbackTitle("extra_notice.md"))
        assertEquals("No extension", licenseFallbackTitle("No_extension"))
    }
}
