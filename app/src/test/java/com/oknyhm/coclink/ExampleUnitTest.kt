package com.oknyhm.coclink

import org.junit.Test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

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

    @Test
    fun treatsOfficialFormatAsUsableOnEveryServer() {
        val conversion = CocLinkConverter.convert(
            "https://link.clashofclans.com/en/?action=OpenLayout&id=TH15%3AHV%3AAAAAMwAAAAJoBLzUIZ7YXvjtHm-bA0v6"
        )

        assertNotNull(conversion)
        assertFalse(conversion!!.isPrivateFormat)
        CocLinkConverter.Server.entries.forEach { assertTrue(conversion.isUsable(it)) }
    }

    @Test
    fun restrictsPrivateFormatToItsOwnServer() {
        // Atrasis-Original 分享出来的链接，末尾带 URL 编码的 base64 补位符
        val conversion = CocLinkConverter.convert(
            "https://link.original.atrasis.cc/cn?action=OpenLayout&id=TH18%3AHV%3AAQAHoGMZGgUAEAXZdg%3D%3D"
        )

        assertNotNull(conversion)
        assertTrue(conversion!!.isPrivateFormat)
        assertTrue(conversion.isUsable(CocLinkConverter.Server.ATRASIS_ORIGINAL))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.INTERNATIONAL))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.NULLS))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.ATRASIS_ULTIMATE))
    }

    @Test
    fun detectsPrivateFormatFromNullsToo() {
        // Null 服分享的链接末尾是单个 %3D
        val conversion = CocLinkConverter.convert(
            "https://link.nulls.gg/nc/en?action=OpenLayout&id=TH15%3AHV%3Aabcdefghijklmnopqrstuvw%3D"
        )

        assertNotNull(conversion)
        assertTrue(conversion!!.isPrivateFormat)
        assertTrue(conversion.isUsable(CocLinkConverter.Server.NULLS))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.ATRASIS_ORIGINAL))
    }

    @Test
    fun recognisesNullsPrefixedSubdomain() {
        // Null 服实际分享链接的域名是 clash.link.nulls.gg（带 clash. 前缀），
        // 应被识别为 Null 服，且其私有格式 ID 只在 Null 服可用。
        val conversion = CocLinkConverter.convert(
            "https://clash.link.nulls.gg/cn?action=OpenLayout&id=TH18%3AHV%3AXCFzh-rMxkXaZmuSBswED1WTVas%3D"
        )

        assertNotNull(conversion)
        assertEquals(CocLinkConverter.Server.NULLS, conversion!!.sourceServer)
        assertTrue(conversion.isPrivateFormat)
        assertTrue(conversion.isUsable(CocLinkConverter.Server.NULLS))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.INTERNATIONAL))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.ATRASIS_ORIGINAL))
        assertFalse(conversion.isUsable(CocLinkConverter.Server.ATRASIS_ULTIMATE))
    }

    @Test
    fun privateFormatOnInternationalDomainIsUnusableEverywhere() {
        // 把私服分享的 ID 手工拼到国际服域名上：国际服并不生成这种格式，
        // 因此不能因为域名写着国际服就认为国际服可用，四个服务器全都不可用。
        val conversion = CocLinkConverter.convert(
            "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AHV%3AAQAHoGMZGgUAEAXZdg%3D%3D"
        )

        assertNotNull(conversion)
        assertTrue(conversion!!.isPrivateFormat)
        assertEquals(null, conversion.privateFormatOrigin)
        CocLinkConverter.Server.entries.forEach { assertFalse(conversion.isUsable(it)) }
    }

    @Test
    fun detectsUnencodedPaddingCharacter() {
        assertTrue(CocLinkConverter.isPrivateFormat("TH15:HV:abcdef=="))
        assertTrue(CocLinkConverter.isPrivateFormat("TH15:HV:abcdef="))
        assertFalse(CocLinkConverter.isPrivateFormat("TH15:HV:AAAAAMwAAAAJoBLzUIZ7YXvjtHm-bA0v6"))
    }

    @Test
    fun buildsNativeDeepLinksForEveryGameClient() {
        val id = "TH18%3AWB%3AAAAAMgAAAAKMlv8h_iFw7haqWxQzq7jq"

        assertEquals(
            "clashofclans://action=OpenLayout&id=$id",
            CocLinkConverter.Server.INTERNATIONAL.buildDeepLink(id)
        )
        assertEquals(
            "nullsclash://action=OpenLayout&id=$id",
            CocLinkConverter.Server.NULLS.buildDeepLink(id)
        )
        assertEquals(
            "atrasis-original://action=OpenLayout&id=$id",
            CocLinkConverter.Server.ATRASIS_ORIGINAL.buildDeepLink(id)
        )
        assertEquals(
            "atrasis-ultimate://action=OpenLayout&id=$id",
            CocLinkConverter.Server.ATRASIS_ULTIMATE.buildDeepLink(id)
        )
    }

    @Test
    fun usesInstalledAndroidPackageNames() {
        assertEquals("com.supercell.clashofclans", CocLinkConverter.Server.INTERNATIONAL.androidPackage)
        assertEquals("nullsclash.night.rel", CocLinkConverter.Server.NULLS.androidPackage)
        assertEquals("com.atrasis.original", CocLinkConverter.Server.ATRASIS_ORIGINAL.androidPackage)
        assertEquals("com.atrasis.live", CocLinkConverter.Server.ATRASIS_ULTIMATE.androidPackage)
    }
}
