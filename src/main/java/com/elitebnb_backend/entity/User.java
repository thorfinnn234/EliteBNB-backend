package com.elitebnb_backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    @JsonIgnore
    private String password;

    private String phoneNumber;

    @Column(length = 1000)
    private String bio;

    private String location;

    @Column(length = 1000)
    private String profileImageUrl;

    // =========================
    // ACCOUNT STATUS
    // =========================

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private AccountStatus accountStatus = AccountStatus.ACTIVE;

    // =========================
    // HOST ONBOARDING
    // =========================

    @Column(nullable = false)
    @Builder.Default
    private boolean hostOnboardingCompleted = false;

    @Column(nullable = false)
    @Builder.Default
    private Integer hostOnboardingStep = 1;

    private String address;

    private String city;

    private String state;

    private String country;

    // =========================
    // EMAIL VERIFICATION
    // =========================

    @Column(nullable = false)
    @Builder.Default
    private boolean emailVerified = false;

    private String verificationCode;

    private LocalDateTime verificationCodeExpiry;

    // Password reset code (hashed) and its expiry; cleared after a successful reset.
    private String passwordResetCode;

    private LocalDateTime passwordResetCodeExpiry;

    private Integer passwordResetAttempts;

    @Column(updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    // =========================
    // ROLE
    // =========================

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;
}
