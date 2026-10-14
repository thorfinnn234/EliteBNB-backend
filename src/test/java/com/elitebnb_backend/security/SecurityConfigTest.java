package com.elitebnb_backend.security;

import com.elitebnb_backend.controller.AuthController;
import com.elitebnb_backend.controller.PropertyController;
import com.elitebnb_backend.dto.AuthResponse;
import com.elitebnb_backend.entity.Role;
import com.elitebnb_backend.service.AuthService;
import com.elitebnb_backend.service.PropertyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({AuthController.class, PropertyController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class SecurityConfigTest {
    private static final String ORIGIN = "https://elitebnb-src.vercel.app";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private PropertyService propertyService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void loginAndPropertyListingAllowAnonymousVercelRequests() throws Exception {
        when(authService.login(any())).thenReturn(
                new AuthResponse("Success", "token", "user@example.com", Role.USER));
        when(propertyService.getAllProperties()).thenReturn(List.of());
        for (String prefix : List.of("", "/api")) {
            mvc.perform(post(prefix + "/auth/login")
                            .header("Origin", ORIGIN)
                            .contentType("application/json")
                            .content("{\"email\":\"user@example.com\",\"password\":\"password\"}"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGIN));
            mvc.perform(get(prefix + "/properties?status=ACTIVE").header("Origin", ORIGIN))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGIN));
        }
    }

    @Test
    void loginFailuresComeFromApplicationValidationRatherThanSecurity() throws Exception {
        when(authService.login(any())).thenThrow(new RuntimeException("Invalid email or password"));
        for (String prefix : List.of("", "/api")) {
            mvc.perform(post(prefix + "/auth/login").header("Origin", ORIGIN)
                            .contentType("application/json").content("{\"email\":\"missing@example.com\",\"password\":\"wrong\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"))
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGIN));
        }
    }

    @Test
    void registrationAndEmailVerificationArePublic() throws Exception {
        for (String prefix : List.of("", "/api")) {
            for (String endpoint : List.of("register", "verify-email", "resend-verification")) {
                mvc.perform(post(prefix + "/auth/" + endpoint)
                                .contentType("application/json").content("{}"))
                        .andExpect(status().isOk());
            }
        }
    }

    @Test
    void preflightAllowsVercelAndRejectsOtherOrigins() throws Exception {
        for (String path : List.of("/auth/login", "/properties", "/api/auth/login", "/api/properties")) {
            mvc.perform(options(path).header("Origin", ORIGIN)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "authorization,content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGIN));
        }
        mvc.perform(options("/auth/login").header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void protectedEndpointsAndHostRolesRemainEnforced() throws Exception {
        for (String prefix : List.of("", "/api")) {
            mvc.perform(get(prefix + "/properties/my")).andExpect(status().isForbidden());
            mvc.perform(post(prefix + "/properties").contentType("application/json").content("{}"))
                    .andExpect(status().isForbidden());
            mvc.perform(get(prefix + "/properties/my").with(user("user").roles("USER")))
                    .andExpect(status().isForbidden());
            mvc.perform(delete(prefix + "/properties/1").with(user("user").roles("USER")))
                    .andExpect(status().isForbidden());
            when(propertyService.getMyProperties(any())).thenReturn(List.of());
            mvc.perform(get(prefix + "/properties/my").with(user("host").roles("HOST")))
                    .andExpect(status().isOk());
        }
        for (String path : List.of("/api/notifications", "/api/bookings/my", "/api/payments/booking/1", "/api/user/profile", "/api/admin/users")) {
            mvc.perform(get(path)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/admin/users").with(user("user").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidJwtDoesNotBlockPublicAccessOrUnlockProtectedEndpoints() throws Exception {
        when(jwtService.extractEmail("expired")).thenThrow(new IllegalArgumentException("Invalid JWT"));
        when(propertyService.getAllProperties()).thenReturn(List.of());
        mvc.perform(get("/properties").header("Authorization", "Bearer expired"))
                .andExpect(status().isOk());
        mvc.perform(get("/properties/my").header("Authorization", "Bearer expired"))
                .andExpect(status().isForbidden());
    }
}
