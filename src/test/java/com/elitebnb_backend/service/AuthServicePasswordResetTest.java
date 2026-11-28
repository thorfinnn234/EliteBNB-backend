package com.elitebnb_backend.service;

import com.elitebnb_backend.dto.ForgotPasswordRequest;
import com.elitebnb_backend.dto.ResetPasswordRequest;
import com.elitebnb_backend.dto.VerifyResetCodeRequest;
import com.elitebnb_backend.entity.User;
import com.elitebnb_backend.repository.UserRepository;
import com.elitebnb_backend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServicePasswordResetTest {

    private static final String EMAIL = "guest@example.com";

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private EmailService emailService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    private AuthService authService;
    private User user;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtService,
                emailService
        );
        user = User.builder()
                .email(EMAIL)
                .password(passwordEncoder.encode("old-password"))
                .emailVerified(true)
                .build();
    }

    @Test
    void forgotPasswordEmailsACodeAndStoresOnlyItsHash() {
        when(userRepository.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));

        authService.forgotPassword(forgot(" " + EMAIL + " "));

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetCode(org.mockito.ArgumentMatchers.eq(EMAIL), code.capture());

        assertThat(code.getValue()).matches("\\d{6}");
        assertThat(user.getPasswordResetCode()).isNotEqualTo(code.getValue());
        assertThat(passwordEncoder.matches(code.getValue(), user.getPasswordResetCode())).isTrue();
        assertThat(user.getPasswordResetCodeExpiry()).isAfter(LocalDateTime.now());
    }

    @Test
    void forgotPasswordForUnknownEmailSucceedsSilently() {
        when(userRepository.findFirstByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        authService.forgotPassword(forgot("nobody@example.com"));

        verifyNoInteractions(emailService);
    }

    @Test
    void resetPasswordWithValidCodeChangesPasswordAndClearsCode() {
        issueCode("123456", LocalDateTime.now().plusMinutes(10));

        authService.resetPassword(reset("123456", "new-password-1"));

        assertThat(passwordEncoder.matches("new-password-1", user.getPassword())).isTrue();
        assertThat(user.getPasswordResetCode()).isNull();
        assertThat(user.getPasswordResetCodeExpiry()).isNull();
    }

    @Test
    void verifyResetCodeDoesNotConsumeTheCode() {
        issueCode("123456", LocalDateTime.now().plusMinutes(10));

        authService.verifyResetCode(verifyRequest("123456"));

        assertThat(user.getPasswordResetCode()).isNotNull();
    }

    @Test
    void expiredCodeIsRejectedAndCleared() {
        issueCode("123456", LocalDateTime.now().minusMinutes(1));

        assertThatThrownBy(() -> authService.resetPassword(reset("123456", "new-password-1")))
                .hasMessage(AuthService.INVALID_RESET_CODE_MESSAGE);

        assertThat(user.getPasswordResetCode()).isNull();
        assertThat(passwordEncoder.matches("old-password", user.getPassword())).isTrue();
    }

    @Test
    void codeIsCancelledAfterFiveWrongGuesses() {
        issueCode("123456", LocalDateTime.now().plusMinutes(10));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.verifyResetCode(verifyRequest("000000")))
                    .hasMessage(AuthService.INVALID_RESET_CODE_MESSAGE);
        }

        assertThat(user.getPasswordResetCode()).isNull();
        assertThatThrownBy(() -> authService.verifyResetCode(verifyRequest("123456")))
                .hasMessage(AuthService.INVALID_RESET_CODE_MESSAGE);
    }

    @Test
    void shortPasswordIsRejectedBeforeTheCodeIsChecked() {
        assertThatThrownBy(() -> authService.resetPassword(reset("123456", "short")))
                .hasMessageContaining("at least 8");

        verify(userRepository, never()).findFirstByEmailIgnoreCase(anyString());
    }

    private void issueCode(String code, LocalDateTime expiry) {
        user.setPasswordResetCode(passwordEncoder.encode(code));
        user.setPasswordResetCodeExpiry(expiry);
        user.setPasswordResetAttempts(0);
        when(userRepository.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
    }

    private static ForgotPasswordRequest forgot(String email) {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail(email);
        return request;
    }

    private static VerifyResetCodeRequest verifyRequest(String code) {
        VerifyResetCodeRequest request = new VerifyResetCodeRequest();
        request.setEmail(EMAIL);
        request.setCode(code);
        return request;
    }

    private static ResetPasswordRequest reset(String code, String newPassword) {
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setEmail(EMAIL);
        request.setCode(code);
        request.setNewPassword(newPassword);
        return request;
    }
}
