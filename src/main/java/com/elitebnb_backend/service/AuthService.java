package com.elitebnb_backend.service;

import com.elitebnb_backend.dto.AuthResponse;
import com.elitebnb_backend.dto.LoginRequest;
import com.elitebnb_backend.dto.RegisterRequest;
import com.elitebnb_backend.dto.VerifyEmailRequest;
import com.elitebnb_backend.dto.ResendVerificationRequest;
import com.elitebnb_backend.dto.ForgotPasswordRequest;
import com.elitebnb_backend.dto.VerifyResetCodeRequest;
import com.elitebnb_backend.dto.ResetPasswordRequest;
import com.elitebnb_backend.entity.AccountStatus;
import com.elitebnb_backend.entity.Role;
import com.elitebnb_backend.entity.User;
import com.elitebnb_backend.repository.UserRepository;
import com.elitebnb_backend.security.JwtService;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Random;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailService emailService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
    }

    // REGISTER
    // REGISTER
    @Transactional
    public void register(RegisterRequest request) {

        Role selfRegistrationRole =
                resolveSelfRegistrationRole(request.getRole());

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }

        String verificationCode =
                String.format(
                        "%06d",
                        new Random().nextInt(1_000_000)
                );

        User user = User.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .password(
                        passwordEncoder.encode(
                                request.getPassword()
                        )
                )
                .phoneNumber(request.getPhoneNumber())
                .role(selfRegistrationRole)
                .emailVerified(false)
                .verificationCode(verificationCode)
                .verificationCodeExpiry(
                        LocalDateTime.now().plusMinutes(10)
                )
                .build();

        userRepository.save(user);

        emailService.sendVerificationCode(
                user.getEmail(),
                verificationCode
        );
    }
    // VERIFY EMAIL
    public void verifyEmail(
            VerifyEmailRequest request
    ) {

        User user = userRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() ->
                        new RuntimeException(
                                "User not found"
                        )
                );

        if (user.isEmailVerified()) {
            throw new RuntimeException(
                    "Email already verified"
            );
        }

        if (user.getVerificationCode() == null
                || !user.getVerificationCode()
                .equals(request.getCode())) {

            throw new RuntimeException(
                    "Invalid verification code"
            );
        }

        if (user.getVerificationCodeExpiry() == null
                || user.getVerificationCodeExpiry()
                .isBefore(LocalDateTime.now())) {

            throw new RuntimeException(
                    "Verification code has expired"
            );
        }

        user.setEmailVerified(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);

        userRepository.save(user);
    }


    // RESEND VERIFICATION CODE
    // RESEND VERIFICATION CODE
    @Transactional
    public void resendVerificationCode(
            ResendVerificationRequest request
    ) {

        User user = userRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() ->
                        new RuntimeException(
                                "User not found"
                        )
                );

        if (user.isEmailVerified()) {
            throw new RuntimeException(
                    "Email already verified"
            );
        }

        String verificationCode =
                String.format(
                        "%06d",
                        new Random().nextInt(1_000_000)
                );

        user.setVerificationCode(verificationCode);
        user.setVerificationCodeExpiry(
                LocalDateTime.now().plusMinutes(10)
        );

        userRepository.save(user);

        emailService.sendVerificationCode(
                user.getEmail(),
                verificationCode
        );
    }    // LOGIN
    public AuthResponse login(
            LoginRequest request
    ) {

        User user = userRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() ->
                        new RuntimeException(
                                "Invalid email or password"
                        )
                );

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword()
        )) {
            throw new RuntimeException(
                    "Invalid email or password"
            );
        }

        if (user.getAccountStatus()
                == AccountStatus.SUSPENDED) {

            throw new RuntimeException(
                    "Account is suspended"
            );
        }

        if (!user.isEmailVerified()) {
            throw new RuntimeException(
                    "Please verify your email before logging in"
            );
        }

        String token =
                jwtService.generateToken(user);

        return new AuthResponse(
                "Login successful",
                token,
                user.getEmail(),
                user.getRole()
        );
    }

    // =========================
    // PASSWORD RESET
    // =========================

    static final String INVALID_RESET_CODE_MESSAGE =
            "Invalid or expired reset code";

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int RESET_CODE_MINUTES = 15;
    private static final int MAX_RESET_ATTEMPTS = 5;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final SecureRandom RESET_CODE_RANDOM = new SecureRandom();

    /**
     * Emails a reset code. Unknown emails get the same silent success so the
     * endpoint cannot be used to discover which addresses have accounts.
     */
    @Transactional
    public void forgotPassword(
            ForgotPasswordRequest request
    ) {

        String email = normalizeEmail(request.getEmail());

        if (email.isEmpty()) {
            throw new RuntimeException("Email is required");
        }

        User user = userRepository.findFirstByEmailIgnoreCase(email).orElse(null);

        if (user == null) {
            // Logged server-side only; the API response stays identical.
            log.warn("Password reset requested for unregistered email: {}", email);
            return;
        }

        String code = String.format(
                "%06d",
                RESET_CODE_RANDOM.nextInt(1_000_000)
        );

        user.setPasswordResetCode(passwordEncoder.encode(code));
        user.setPasswordResetCodeExpiry(
                LocalDateTime.now().plusMinutes(RESET_CODE_MINUTES)
        );
        user.setPasswordResetAttempts(0);

        userRepository.save(user);

        emailService.sendPasswordResetCode(user.getEmail(), code);
    }

    /**
     * Checks a reset code without consuming it, so the UI can move to the
     * new-password step only with a code that will be accepted.
     */
    @Transactional(noRollbackFor = RuntimeException.class)
    public void verifyResetCode(
            VerifyResetCodeRequest request
    ) {
        requireValidResetCode(request.getEmail(), request.getCode());
    }

    @Transactional(noRollbackFor = RuntimeException.class)
    public void resetPassword(
            ResetPasswordRequest request
    ) {

        String newPassword = request.getNewPassword();

        if (newPassword == null
                || newPassword.length() < MIN_PASSWORD_LENGTH) {

            throw new RuntimeException(
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters"
            );
        }

        User user = requireValidResetCode(
                request.getEmail(),
                request.getCode()
        );

        user.setPassword(passwordEncoder.encode(newPassword));
        clearPasswordReset(user);

        userRepository.save(user);
    }

    /**
     * Returns the user when the code matches and is unexpired. Wrong guesses are
     * counted and the code is cancelled after MAX_RESET_ATTEMPTS, so a 6-digit
     * code cannot be brute-forced within its lifetime.
     */
    private User requireValidResetCode(
            String rawEmail,
            String code
    ) {

        String email = normalizeEmail(rawEmail);
        String trimmedCode = code == null ? "" : code.trim();

        User user = email.isEmpty()
                ? null
                : userRepository.findFirstByEmailIgnoreCase(email).orElse(null);

        if (user == null
                || user.getPasswordResetCode() == null
                || user.getPasswordResetCodeExpiry() == null
                || trimmedCode.isEmpty()) {

            throw new RuntimeException(INVALID_RESET_CODE_MESSAGE);
        }

        if (user.getPasswordResetCodeExpiry().isBefore(LocalDateTime.now())) {
            clearPasswordReset(user);
            userRepository.save(user);

            throw new RuntimeException(INVALID_RESET_CODE_MESSAGE);
        }

        if (!passwordEncoder.matches(trimmedCode, user.getPasswordResetCode())) {
            int attempts = user.getPasswordResetAttempts() == null
                    ? 1
                    : user.getPasswordResetAttempts() + 1;

            if (attempts >= MAX_RESET_ATTEMPTS) {
                clearPasswordReset(user);
            } else {
                user.setPasswordResetAttempts(attempts);
            }

            userRepository.save(user);

            throw new RuntimeException(INVALID_RESET_CODE_MESSAGE);
        }

        return user;
    }

    private void clearPasswordReset(User user) {
        user.setPasswordResetCode(null);
        user.setPasswordResetCodeExpiry(null);
        user.setPasswordResetAttempts(null);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim();
    }

    private Role resolveSelfRegistrationRole(
            Role requestedRole
    ) {

        Role role =
                requestedRole != null
                        ? requestedRole
                        : Role.USER;

        if (role == Role.ADMIN) {
            throw new RuntimeException(
                    "Admin accounts cannot be created through public registration"
            );
        }

        return role;
    }
}
