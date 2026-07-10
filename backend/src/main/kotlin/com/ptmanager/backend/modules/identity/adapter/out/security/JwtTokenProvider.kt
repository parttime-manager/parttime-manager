package com.ptmanager.backend.modules.identity.adapter.out.security

import com.ptmanager.backend.modules.identity.application.port.out.TokenProvider
import com.ptmanager.backend.modules.identity.api.UserRole
import io.jsonwebtoken.Claims
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import java.util.Date
import javax.crypto.SecretKey
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * JWT 액세스/리프레시 토큰 발급·검증. HS256 대칭키 서명.
 * 토큰 subject = userId, 액세스 토큰에는 role 클레임 포함.
 */
@Component
class JwtTokenProvider(
    @Value("\${jwt.secret}") secret: String,
    @Value("\${jwt.access-token-expiration-ms}") private val accessTokenExpirationMs: Long,
    @Value("\${jwt.refresh-token-expiration-ms}") private val refreshTokenExpirationMs: Long,
) : TokenProvider {

    private val key: SecretKey = Keys.hmacShaKeyFor(secret.toByteArray())
    private val parser = Jwts.parser().verifyWith(key).build()

    override val accessTokenExpirySeconds: Long
        get() = accessTokenExpirationMs / 1000

    override fun createAccessToken(userId: Long, role: String): String =
        buildToken(userId, role, accessTokenExpirationMs)

    override fun createRefreshToken(userId: Long): String =
        buildToken(userId, null, refreshTokenExpirationMs)

    fun parseAccessToken(token: String): Claims? =
        parseVerified(token, "ACCESS")?.takeIf { claims ->
            UserRole.entries.any { it.name == claims["role"] }
        }

    override fun verifiedRefreshUserId(token: String): Long? =
        parseVerified(token, "REFRESH")?.takeUnless { it.containsKey("role") }?.subject?.toLongOrNull()

    private fun parseVerified(token: String, expected: String): Claims? = try {
        val claims = parser.parseSignedClaims(token).payload
        // 기존 서명 토큰은 type 없이 액세스 토큰에만 role을 담았다.
        claims.takeIf {
            it.expiration != null && it.subject?.toLongOrNull() != null &&
                (!it.containsKey("type") || it["type"] == expected)
        }
    } catch (ex: JwtException) {
        null
    } catch (ex: IllegalArgumentException) {
        null
    }

    private fun buildToken(userId: Long, role: String?, expirationMs: Long): String {
        val now = Date()
        val builder = Jwts.builder()
            .subject(userId.toString())
            .claim("type", if (role == null) "REFRESH" else "ACCESS")
            .issuedAt(now)
            .expiration(Date(now.time + expirationMs))
            .signWith(key)
        if (role != null) {
            builder.claim("role", role)
        }
        return builder.compact()
    }

}
