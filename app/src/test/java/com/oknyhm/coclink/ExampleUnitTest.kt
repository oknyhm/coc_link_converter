package com.oknyhm.coclink

import org.junit.Test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull

class ExampleUnitTest {
    @Test
    fun extractsAndConvertsLinksFromLongText() {
        val input = """
            第一套：https://link.clashofclans.com/en/?action=OpenLayout&id=abc%3A123
            第二套 https://link.nulls.gg/nc/en?action=OpenLayout&id=def%3A456，后面还有说明。
            https://example.com/path?id=ignored
        """.trimIndent()

        val links = CocLinkConverter.extractLinks(input)
        assertEquals(3, links.size)

        val conversions = links.mapNotNull(CocLinkConverter::convert)
        assertEquals(3, conversions.size)
        assertEquals(CocLinkConverter.Server.INTERNATIONAL, conversions[0].sourceServer)
        assertEquals(CocLinkConverter.Server.NULLS, conversions[1].sourceServer)
        assertEquals(null, conversions[2].sourceServer)
        assertEquals(
            "https://link.ultimate.atrasis.cc/en?action=OpenLayout&id=def%3A456",
            conversions[1].links[CocLinkConverter.Server.ATRASIS_ULTIMATE]
        )
    }

    @Test
    fun keepsUnrecognisedHostConvertibleWhenItContainsAnId() {
        val conversion = CocLinkConverter.convert("https://unknown.example/?id=layout-123")

        assertNotNull(conversion)
        assertEquals(null, conversion?.sourceServer)
    }
}
