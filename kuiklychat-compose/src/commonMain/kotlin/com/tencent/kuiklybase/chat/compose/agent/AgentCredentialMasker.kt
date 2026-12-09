package com.tencent.kuiklybase.chat.compose.agent

/**
 * Display-only credential masker that redacts private key blocks, URL passwords,
 * cloud/API/VCS tokens, JWTs, Bearer headers, and query tickets without mutating stored records.
 */
public object AgentCredentialMasker {
    private val PEM_BLOCK = Regex(
        "-----BEGIN ([A-Z0-9 ]*PRIVATE KEY)-----[\\s\\S]*?-----END \\1-----",
    )
    private val PEM_HEADER_ONLY = Regex(
        "-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[A-Za-z0-9+/=\\r\\n\\s]{16,}",
    )
    private val URL_CREDENTIALS = Regex(
        "([a-zA-Z][a-zA-Z0-9+.-]*://)([^\\s/:@?#]+):([^\\s/@?#]+)@",
    )
    private val BEARER_TOKEN = Regex(
        "(?i)\\b(Bearer\\s+)([A-Za-z0-9._~+/=-]{16,})",
    )
    private val QUERY_SECRET = Regex(
        "(?i)([?&](?:ticket|token|access_token|refresh_token|api_key|apikey)=)([^&#\\s\"']+)",
    )
    private val JWT_TOKEN = Regex(
        "\\b(eyJ[A-Za-z0-9_-]{8,}\\.eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,})\\b",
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
        var masked = text
        if (masked.contains("-----BEGIN ")) {
            masked = PEM_BLOCK.replace(masked) { m ->
                "-----BEGIN ${m.groupValues[1]}-----\n[REDACTED]\n-----END ${m.groupValues[1]}-----"
            }
            masked = PEM_HEADER_ONLY.replace(masked, "[REDACTED PRIVATE KEY]")
        }
        if (masked.contains("://")) {
            masked = URL_CREDENTIALS.replace(masked) { m ->
                "${m.groupValues[1]}${m.groupValues[2]}:****@"
            }
        }
        if (masked.contains("?") || masked.contains("&")) {
            masked = QUERY_SECRET.replace(masked) { m ->
                "${m.groupValues[1]}****"
            }
        }
        masked = BEARER_TOKEN.replace(masked) { m ->
            "${m.groupValues[1]}${redactToken(m.groupValues[2])}"
        }
        if (masked.contains("eyJ")) {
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
        masked = PREFIXED_TOKENS.replace(masked) { m -> redactToken(m.groupValues[1]) }
        return masked
    }

    private fun redactToken(token: String): String {
        if (token.length <= 8) return "****"
        return "${token.take(4)}****${token.takeLast(4)}"
    }
}
