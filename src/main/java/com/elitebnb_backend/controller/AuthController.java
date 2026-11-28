package com.elitebnb_backend.controller;

import com.elitebnb_backend.dto.AuthResponse;
import com.elitebnb_backend.dto.LoginRequest;
import com.elitebnb_backend.dto.RegisterRequest;
import com.elitebnb_backend.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.elitebnb_backend.dto.VerifyEmailRequest;
import com.elitebnb_backend.dto.ResendVerificationRequest;
import com.elitebnb_backend.dto.ForgotPasswordRequest;
import com.elitebnb_backend.dto.VerifyResetCodeRequest;
import com.elitebnb_backend.dto.ResetPasswordRequest;

@RestController
@RequestMapping({"/api/auth", "/auth"})
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<String> register(
            @RequestBody RegisterRequest request
    ) {
        authService.register(request);

        return ResponseEntity.ok(
                "User registered successfully"
        );
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @RequestBody LoginRequest request
    ) {
        return ResponseEntity.ok(
                authService.login(request)
        );
    }
    @PostMapping("/verify-email")
    public ResponseEntity<String> verifyEmail(
            @RequestBody VerifyEmailRequest request
    ) {

        authService.verifyEmail(request);

        return ResponseEntity.ok(
                "Email verified successfully"
        );
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<String> resendVerification(
            @RequestBody ResendVerificationRequest request
    ) {

        authService.resendVerificationCode(request);

        return ResponseEntity.ok(
                "Verification code resent successfully"
        );
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<String> forgotPassword(
            @RequestBody ForgotPasswordRequest request
    ) {

        authService.forgotPassword(request);

        // Same response whether or not the email exists.
        return ResponseEntity.ok(
                "If an account exists for this email, a reset code has been sent"
        );
    }

    @PostMapping("/verify-reset-code")
    public ResponseEntity<String> verifyResetCode(
            @RequestBody VerifyResetCodeRequest request
    ) {

        authService.verifyResetCode(request);

        return ResponseEntity.ok(
                "Reset code verified"
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<String> resetPassword(
            @RequestBody ResetPasswordRequest request
    ) {

        authService.resetPassword(request);

        return ResponseEntity.ok(
                "Password reset successfully"
        );
    }
}
