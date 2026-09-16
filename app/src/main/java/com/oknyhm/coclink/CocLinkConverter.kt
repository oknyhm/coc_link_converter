package com.oknyhm.coclink

import java.net.URI

/**
 * 部落冲突阵型链接转换器。
 * 不同服务器的阵型链接前缀不同，但后缀（id 参数）一致。
 * 语言代码（cn/en/ru 等）统一转为 en。
 *
 * 服务器之间只存在「单向兼容」：
 * - 国际服生成的官方格式 ID（无补位符），四个服务器都能识别，可任意互转
 * - 私服（Null / Atrasis）的分享功能生成的是各自的私有格式（带 base64 补位符），
 *   只有生成它的那个服务器能识别，转到任何其他服务器都会提示「阵型无效」
 */
object CocLinkConverter {

    enum class Server(
        val displayName: String,
        val domain: String,
        /** 域名后的路径前缀（含语言），如 "/en/"、"/nc/en"、"/en" */
        val pathPrefix: String,
        /** Android 客户端包名，用于绕过浏览器并精确打开对应游戏。 */
        val androidPackage: String,
        /** 游戏客户端在 AndroidManifest 中声明的 deep-link scheme。 */
        val appScheme: String
    ) {
        INTERNATIONAL(
            "国际服",
            "link.clashofclans.com",
            "/en/",
            "com.supercell.clashofclans",
            "clashofclans"
        ),
        NULLS(
            "Null服",
            "link.nulls.gg",
            "/nc/en",
            "nullsclash.night.rel",
            "nullsclash"
        ),
        ATRASIS_ORIGINAL(
            "Atrasis-Original",
            "link.original.atrasis.cc",
            "/en",
            "com.atrasis.original",
            "atrasis-original"
        ),
        ATRASIS_ULTIMATE(
            "Atrasis-Ultimate",
            "link.ultimate.atrasis.cc",
            "/en",
            "com.atrasis.live",
            "atrasis-ultimate"
        );

        fun buildUrl(id: String): String =
            "https://$domain$pathPrefix?action=OpenLayout&id=$id"

        /** 构造游戏原生 deep link；id 保持原始 URL 编码，避免破坏阵型数据。 */
        fun buildDeepLink(id: String): String =
            "$appScheme://action=OpenLayout&id=$id"

        /**
         * 判断 host 是否属于该服务器。
         * 用后缀匹配以兼容私服分享链接带前缀子域的情况，
         * 例如 Null 服分享出的链接域名是 clash.link.nulls.gg，而非规范域名 link.nulls.gg。
         */
        fun matchesHost(host: String): Boolean {
            val h = host.lowercase()
            val d = domain.lowercase()
            return h == d || h.endsWith(".$d")
        }
    }

    /**
     * 转换结果。
     * @param sourceServer 识别到的来源服务器，未识别则为 null
     * @param id 提取到的阵型 ID
     * @param links 四个服务器各自对应的完整链接
     * @param isPrivateFormat 是否为私服分享功能生成的私有格式，此时只有源服务器可用
     */
    data class ConversionResult(
        val sourceServer: Server?,
        val id: String,
        val links: Map<Server, String>,
        val isPrivateFormat: Boolean
    ) {
        /**
         * 私有格式 ID 的来源服务器。
         * 域名是私服时即为该私服；域名是国际服（或未识别）时无法确定来源，返回 null。
         */
        val privateFormatOrigin: Server?
            get() = sourceServer?.takeIf { it != Server.INTERNATIONAL }

        /**
         * 该服务器的链接在当前 ID 格式下是否可用。
         *
         * 私有格式的 ID 只在「生成它的服务器」内有效。国际服不生成私有格式，
         * 因此「国际服域名 + 私有格式 ID」是无效组合 —— 四个服务器全都不可用，
         * 不能因为域名写着国际服就认为国际服能用。
         */
        fun isUsable(server: Server): Boolean = when {
            !isPrivateFormat -> true
            privateFormatOrigin == null -> false
            else -> server == privateFormatOrigin
        }
    }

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

        val sourceServer = Server.entries.firstOrNull { it.matchesHost(host) }
        val links = Server.entries.associateWith { it.buildUrl(rawId) }

        return ConversionResult(sourceServer, rawId, links, isPrivateFormat(rawId))
    }

    /**
     * 判断 ID 是否为私服分享功能生成的私有格式。
     * 私服链接带 base64 补位符（原文 `=`，URL 编码后为 `%3D`），而官方格式的字母表不含该字符，
     * 因此只要出现补位符就一定不是四服通用的官方格式。
     */
    fun isPrivateFormat(rawId: String): Boolean =
        rawId.contains("%3D", ignoreCase = true) || rawId.contains('=')

    /** Extracts every HTTP(S) link from free-form text, preserving their order. */
    fun extractLinks(text: String): List<String> =
        linkPattern.findAll(text)
            .map { match -> match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '，', '。', '！', '？', '）', '】', '》') }
            .filter { it.isNotEmpty() }
            .toList()

    private val linkPattern = Regex("""https?://[A-Za-z0-9._~:/?@!%&=+;,#*'()-]+""", RegexOption.IGNORE_CASE)
}
