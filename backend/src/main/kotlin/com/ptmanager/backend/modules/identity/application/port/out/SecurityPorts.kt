package com.ptmanager.backend.modules.identity.application.port.out

interface TokenProvider {
    val accessTokenExpirySeconds: Long
    fun createAccessToken(userId: Long, role: String): String
    fun createRefreshToken(userId: Long): String
    fun verifiedRefreshUserId(token: String): Long?
}

interface CurrentUserProvider {
    fun userId(): Long
}
