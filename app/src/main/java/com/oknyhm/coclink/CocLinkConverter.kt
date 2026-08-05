package com.oknyhm.coclink

import java.net.URI

/**
 * 部落冲突阵型链接转换器。
 * 不同服务器的阵型链接前缀不同，但后缀（id 参数）一致。
 * 语言代码（cn/en/ru 等）统一转为 en。
 */
object CocLinkConverter {

    enum class Server(
        val displayName: String,
        val domain: String,
        /** 域名后的路径前缀（含语言），如 "/en/"、"/nc/en"、"/en" */
        val pathPrefix: String
    ) {
        INTERNATIONAL("国际服", "link.clashofclans.com", "/en/"),
        NULLS("Null服", "link.nulls.gg", "/nc/en"),
        ATRASIS_ORIGINAL("Atrasis-Original", "link.original.atrasis.cc", "/en"),
        ATRASIS_ULTIMATE("Atrasis-Ultimate", "link.ultimate.atrasis.cc", "/en");

        fun buildUrl(id: String): String =
            "https://$domain$pathPrefix?action=OpenLayout&id=$id"
    }

    /**
     * 转换结果。
     * @param sourceServer 识别到的来源服务器，未识别则为 null
     * @param id 提取到的阵型 ID
     * @param links 四个服务器各自对应的完整链接
     */
    data class ConversionResult(
        val sourceServer: Server?,
        val id: String,
        val links: Map<Server, String>
    )

    /**
     * 输入一个任意服的阵型链接，返回四个服的完整链接。
     * 无法解析时返回 null。
     */
    fun convert(rawUrl: String): ConversionResult? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        // 用字符串直接提取 id 参数原始值，保留 URL 编码（如 %3A）
        // Uri.getQueryParameter() 会自动解码，导致输出链接失效
        val rawId = Regex("[?&]id=([^&#]+)").find(trimmed)?.groupValues?.get(1)
            ?.takeIf { it.isNotEmpty() } ?: return null

        val host = try {
            URI(trimmed).host
        } catch (_: Exception) {
            return null
        }

        val sourceServer = Server.entries.firstOrNull { it.domain == host }
        val links = Server.entries.associateWith { it.buildUrl(rawId) }

        return ConversionResult(sourceServer, rawId, links)
    }

    /** Extracts every HTTP(S) link from free-form text, preserving their order. */
    fun extractLinks(text: String): List<String> =
        linkPattern.findAll(text)
            .map { match -> match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '，', '。', '！', '？', '）', '】', '》') }
            .filter { it.isNotEmpty() }
            .toList()

    private val linkPattern = Regex("""https?://[A-Za-z0-9._~:/?@!%&=+;,#*'()-]+""", RegexOption.IGNORE_CASE)
}
