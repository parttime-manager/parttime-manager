package com.ptmanager.backend.modules.identity.adapter.inbound.web

import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.application.auth.*
import com.ptmanager.backend.modules.identity.application.user.from
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
) {

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(@Valid @RequestBody request: SignupRequest): TokenResponse =
        authService.signup(request.email, request.password, request.name, request.role)

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): TokenResponse =
        authService.login(request.email, request.password)

    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody request: RefreshRequest): TokenResponse =
        authService.refresh(request.refreshToken)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(
        @AuthenticationPrincipal userId: Long,
        @RequestBody(required = false) request: LogoutRequest?,
    ) {
        authService.logout(userId, request?.deviceToken)
    }

    @GetMapping("/me")
    fun me(@AuthenticationPrincipal userId: Long): UserResponse = UserResponse.from(authService.getMe(userId))
}
