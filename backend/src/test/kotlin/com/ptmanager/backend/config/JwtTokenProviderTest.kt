package com.ptmanager.backend.config

import com.ptmanager.backend.configuration.*

import com.ptmanager.backend.modules.identity.adapter.out.security.JwtTokenProvider
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import java.util.Date
import java.util.UUID
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class JwtTokenProviderTest {
    private val secret = UUID.randomUUID().toString()
    private val provider = JwtTokenProvider(secret, 60_000, 120_000)

    @Test
    fun legacyTokensRetainOnlyTheirOriginalPurpose() {
        fun legacy() = Jwts.builder().subject("42").expiration(Date(System.currentTimeMillis() + 60_000))
            .signWith(Keys.hmacShaKeyFor(secret.toByteArray()))
        val access = legacy().claim("role", "EMPLOYEE").compact()
        val refresh = legacy().compact()
        assertNotNull(provider.parseAccessToken(access))
        assertNull(provider.verifiedRefreshUserId(access))
        assertNull(provider.parseAccessToken(refresh))
        assertEquals(42L, provider.verifiedRefreshUserId(refresh))
    }

    @Test
    fun oneVerifiedPayloadProvidesTheSubjectAndRole() {
        val claims = provider.parseAccessToken(provider.createAccessToken(42L, "EMPLOYEE"))!!
        assertEquals("42", claims.subject)
        assertEquals("EMPLOYEE", claims["role"])
        assertEquals("ACCESS", claims["type"])
        val refresh = provider.createRefreshToken(42L)
        assertEquals(42L, provider.verifiedRefreshUserId(refresh))
        assertNull(provider.parseAccessToken(refresh))
        assertNull(provider.verifiedRefreshUserId(provider.createAccessToken(42L, "EMPLOYER")))
        assertNull(provider.parseAccessToken(provider.createAccessToken(42L, "UNKNOWN")))
    }

    @Test
    fun invalidExpiredAndWronglySignedTokensRemainUnauthenticated() {
        assertNull(provider.parseAccessToken("broken"))
        assertNull(provider.parseAccessToken(""))
        val other = JwtTokenProvider(UUID.randomUUID().toString(), 60_000, 120_000)
        assertNull(provider.parseAccessToken(other.createAccessToken(42L, "EMPLOYEE")))
        val expired = JwtTokenProvider(secret, -60_000, -60_000)
        assertNull(provider.parseAccessToken(expired.createAccessToken(42L, "EMPLOYEE")))
    }
}
