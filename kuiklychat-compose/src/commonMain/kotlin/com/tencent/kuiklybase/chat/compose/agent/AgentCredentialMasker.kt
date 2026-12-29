package com.tencent.kuiklybase.chat.compose.agent

/**
 * Display-only credential masker that redacts private key blocks, URL passwords,
 * cloud/API/VCS tokens, JWTs, Bearer headers, and query tickets without mutating stored records.
 */
public object AgentCredentialMasker {
    private const val MAX_SINGLE_PASS_CHARS = 65_536
    private const val CHUNK_TARGET_CHARS = 32_768

    private val QUERY_SECRET_HINTS = arrayOf("ticket=", "token=", "api_key=", "apikey=")
    private val PREFIXED_TOKEN_HINTS = arrayOf(
        "ghp_", "gho_", "ghu_", "ghs_", "ghr_",
        "github_pat_", "glpat-", "npm_", "hf_",
        "AKIA", "ASIA", "LTAI", "AKID",
        "xox", "_live_", "_test_", "whsec_",
    )

    private val PEM_BLOCK = Regex(
        "-----BEGIN ([A-Z0-9 ]{0,40}PRIVATE KEY)-----[\\s\\S]{0,16384}?-----END \\1-----",
    )
    private val PEM_HEADER_ONLY = Regex(
        "-----BEGIN [A-Z0-9 ]{0,40}PRIVATE KEY-----[A-Za-z0-9+/=\\s]{16,}",
    )
    private val URL_CREDENTIALS = Regex(
        "([a-zA-Z][a-zA-Z0-9+.-]{0,24}://)([^\\s/:@?#]{1,256}):([^\\s/@?#]{1,512})@",
    )
    private val BEARER_TOKEN = Regex(
        "(?i)\\b(Bearer\\s{1,8})([A-Za-z0-9._~+/=-]{16,})",
    )
    private val QUERY_SECRET = Regex(
        "(?i)([?&](?:ticket|token|access_token|refresh_token|api_key|apikey)=)([^&#\\s\"']+)",
    )
    private val JWT_TOKEN = Regex(
        "\\b(eyJ[A-Za-z0-9_-]{8,4096}\\.eyJ[A-Za-z0-9_-]{8,4096}\\.[A-Za-z0-9_-]{8,4096})\\b",
    )
    private val SK_TOKEN = Regex(
        "(?<![A-Za-z0-9_-])(sk-[A-Za-z0-9_-]{20,})(?![A-Za-z0-9_-])",
    )
    private val GOOGLE_KEY = Regex(
        "(?<![A-Za-z0-9_-])(AIza[A-Za-z0-9_-]{35})(?![A-Za-z0-9_-])",
    )
    private val PREFIXED_TOKENS = Regex(
        "(?<![A-Za-z0-9_-])(" +
            "gh[pousr]_[A-Za-z0-9]{36,}|" +
            "github_pat_[A-Za-z0-9_]{22,}|" +
            "glpat-[A-Za-z0-9_-]{20,}|" +
            "npm_[A-Za-z0-9]{36,}|" +
            "hf_[A-Za-z0-9]{30,}|" +
            "(?:AKIA|ASIA)[A-Z0-9]{16}(?![A-Z0-9])|" +
            "LTAI[A-Za-z0-9]{12,20}(?![A-Z0-9])|" +
            "AKID[A-Za-z0-9]{28,36}(?![A-Z0-9])|" +
            "xox[abprs]-[A-Za-z0-9-]{10,}|" +
            "(?:sk|rk)_(?:live|test)_[A-Za-z0-9]{16,}|" +
            "whsec_[A-Za-z0-9]{24,}" +
            ")(?![A-Za-z0-9_-])",
    )

    public fun mask(text: String): String {
        if (text.length < 12) return text
        if (text.length <= MAX_SINGLE_PASS_CHARS || text.contains("-----BEGIN ")) {
            return maskSegment(text)
        }
        return maskByLineChunks(text)
    }

    private fun maskByLineChunks(text: String): String {
        val out = StringBuilder(text.length)
        var start = 0
        while (start < text.length) {
            val minEnd = (start + CHUNK_TARGET_CHARS).coerceAtMost(text.length)
            val end = if (minEnd >= text.length) {
                text.length
            } else {
                val nl = text.indexOf('\n', minEnd)
                if (nl >= 0) nl + 1 else text.length
            }
            out.append(maskSegment(text.substring(start, end)))
            start = end
        }
        return out.toString()
    }

    private fun maskSegment(text: String): String {
        if (text.length < 12) return text
        var masked = text
        if (masked.contains("-----BEGIN ") && masked.contains("PRIVATE KEY-----")) {
            if (masked.contains("-----END ")) {
                masked = PEM_BLOCK.replace(masked) { m ->
                    "-----BEGIN ${m.groupValues[1]}-----\n[REDACTED]\n-----END ${m.groupValues[1]}-----"
                }
            }
            masked = PEM_HEADER_ONLY.replace(masked, "[REDACTED PRIVATE KEY]")
        }
        if (masked.contains("://") && masked.contains('@')) {
            masked = URL_CREDENTIALS.replace(masked) { m ->
                "${m.groupValues[1]}${m.groupValues[2]}:****@"
            }
        }
        if (masked.contains('=') &&
            (masked.contains('?') || masked.contains('&')) &&
            containsAnyIgnoreCase(masked, QUERY_SECRET_HINTS)
        ) {
            masked = QUERY_SECRET.replace(masked) { m ->
                "${m.groupValues[1]}****"
            }
        }
        if (masked.contains("bearer", ignoreCase = true)) {
            masked = BEARER_TOKEN.replace(masked) { m ->
                "${m.groupValues[1]}${redactToken(m.groupValues[2])}"
            }
        }
        if (masked.contains(".eyJ") && masked.contains("eyJ")) {
            masked = JWT_TOKEN.replace(masked) { m -> redactToken(m.groupValues[1]) }
        }
        if (masked.contains("sk-")) {
            masked = SK_TOKEN.replace(masked) { m ->
                val value = m.groupValues[1]
                if (value.any { it.isDigit() }) redactToken(value) else value
            }
        }
        if (masked.contains("AIza")) {
            masked = GOOGLE_KEY.replace(masked) { m -> redactToken(m.groupValues[1]) }
        }
        if (containsAny(masked, PREFIXED_TOKEN_HINTS)) {
            masked = PREFIXED_TOKENS.replace(masked) { m -> redactToken(m.groupValues[1]) }
        }
        return masked
    }

    private fun containsAny(text: String, hints: Array<String>): Boolean {
        for (hint in hints) {
            if (text.contains(hint)) return true
        }
        return false
    }

    private fun containsAnyIgnoreCase(text: String, hints: Array<String>): Boolean {
        for (hint in hints) {
            if (text.contains(hint, ignoreCase = true)) return true
        }
        return false
    }

    private fun redactToken(token: String): String {
        if (token.length <= 8) return "****"
        return "${token.take(4)}****${token.takeLast(4)}"
    }
}
