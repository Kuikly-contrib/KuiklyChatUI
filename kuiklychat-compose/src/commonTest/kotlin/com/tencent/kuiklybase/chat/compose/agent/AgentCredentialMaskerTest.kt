package com.tencent.kuiklybase.chat.compose.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentCredentialMaskerTest {

    @Test
    fun masksAllCredentialCategoriesAndPreservesBenignText() {
        val benign = "git status && https://example.com/docs/readme?page=2&sort=asc"
        assertEquals(benign, AgentCredentialMasker.mask(benign))

        val pem = "-----BEGIN RSA PRIVATE KEY-----\nMIIEowIBAAKCAQEA1234567890abcdef\n-----END RSA PRIVATE KEY-----"
        assertEquals(
            "-----BEGIN RSA PRIVATE KEY-----\n[REDACTED]\n-----END RSA PRIVATE KEY-----",
            AgentCredentialMasker.mask(pem),
        )

        val truncatedPem = "-----BEGIN PRIVATE KEY-----\nMIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcw"
        assertEquals("[REDACTED PRIVATE KEY]", AgentCredentialMasker.mask(truncatedPem))

        assertEquals(
            "clone https://alice:****@git.example.com/org/repo.git",
            AgentCredentialMasker.mask("clone https://alice:s3cr3tPass@git.example.com/org/repo.git"),
        )

        assertEquals(
            "GET /api?token=****&page=1&API_KEY=****",
            AgentCredentialMasker.mask("GET /api?token=abc123xyz&page=1&API_KEY=secret999"),
        )

        assertEquals(
            "Authorization: bearer abcd****wxyz",
            AgentCredentialMasker.mask("Authorization: bearer abcdef0123456789wxyz"),
        )

        val jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3OCJ9.signature12345678"
        val maskedJwt = AgentCredentialMasker.mask("jwt=$jwt")
        assertTrue(maskedJwt.startsWith("jwt=eyJh****5678"))
        assertFalse(maskedJwt.contains("signature12345678"))

        val skSecret = "sk-proj1234567890abcdefghij"
        assertEquals("sk-p****ghij", AgentCredentialMasker.mask(skSecret))
        val skNoDigits = "sk-abcdefghijklmnopqrstuvwx"
        assertEquals(skNoDigits, AgentCredentialMasker.mask(skNoDigits))

        val ghToken = "ghp_1234567890abcdefghijklmnopqrstuvwxyz"
        assertEquals("ghp_****wxyz", AgentCredentialMasker.mask(ghToken))
        val awsKey = "AKIA1234567890ABCDEF"
        assertEquals("AKIA****CDEF", AgentCredentialMasker.mask(awsKey))
        val stripeKey = "sk_live_1234567890abcdef"
        assertEquals("sk_l****cdef", AgentCredentialMasker.mask(stripeKey))
    }

    @Test
    fun handlesPathologicalLargePayloadsLinearlyWithoutMissingTrailingSecrets() {
        val longSchemePrefix = "a".repeat(60_000) + " https://bob:topsecret@example.com/a"
        val maskedUrl = AgentCredentialMasker.mask(longSchemePrefix)
        assertTrue(maskedUrl.endsWith("https://bob:****@example.com/a"))
        assertFalse(maskedUrl.contains("topsecret"))

        val fakePemHeader = "-----BEGIN " + "A".repeat(60_000) + "-----"
        assertEquals(fakePemHeader, AgentCredentialMasker.mask(fakePemHeader))

        val hugeTruncatedPem = "-----BEGIN EC PRIVATE KEY-----\n" + "AbCd0123+/=\n".repeat(4_500)
        assertEquals("[REDACTED PRIVATE KEY]", AgentCredentialMasker.mask(hugeTruncatedPem))

        val hugeBashLog = buildString {
            repeat(2_000) { idx ->
                append("step-").append(idx).append(": git diff && echo ok && https://example.com/item/").append(idx).append('\n')
            }
            append("Authorization: Bearer 0123456789abcdef9876543210\n")
            append("token=ghp_1234567890abcdefghijklmnopqrstuvwxyz\n")
        }
        assertTrue(hugeBashLog.length > 65_536)
        val maskedLog = AgentCredentialMasker.mask(hugeBashLog)
        assertFalse(maskedLog.contains("0123456789abcdef9876543210"))
        assertFalse(maskedLog.contains("ghp_1234567890abcdefghijklmnopqrstuvwxyz"))
        assertTrue(maskedLog.contains("Authorization: Bearer 0123****3210"))
        assertTrue(maskedLog.contains("token=ghp_****wxyz"))
    }
}
