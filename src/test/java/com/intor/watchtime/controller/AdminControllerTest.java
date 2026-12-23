package com.intor.watchtime.controller;

import com.intor.watchtime.config.auth.SecurityConfig;
import com.intor.watchtime.dto.response.AdminStatsResponse;
import com.intor.watchtime.entity.Role;
import com.intor.watchtime.entity.User;
import com.intor.watchtime.service.AdminService;
import com.intor.watchtime.service.CurrentUserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminController.class, properties = {
        "app.frontend-url=http://localhost:5173",
        "cors.allowed-origins=http://localhost:5173",
        "spring.security.oauth2.client.provider.auth0.issuer-uri=https://issuer.example.com/",
        "spring.security.oauth2.client.registration.auth0.client-id=test-client",
        "spring.security.oauth2.client.registration.auth0.client-secret=test-secret"
})
@Import(SecurityConfig.class)
class AdminControllerTest {

    private static final String STATS = "/api/v1/admin/stats";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminService adminService;

    @MockitoBean
    private CurrentUserService currentUserService;

    @MockitoBean
    private ClientRegistrationRepository clientRegistrationRepository;

    @ParameterizedTest
    @ValueSource(strings = {STATS, "/api/v1/admin/users", "/api/v1/admin/not-there-yet"})
    @DisplayName("nobody signed in gets 401")
    void rejectsAnonymous(String path) throws Exception {
        when(currentUserService.find()).thenReturn(Optional.empty());

        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(adminService);
    }

    @ParameterizedTest
    @ValueSource(strings = {STATS, "/api/v1/admin/users", "/api/v1/admin/not-there-yet"})
    @DisplayName("a signed-in user who is not an admin gets 403")
    void rejectsNonAdmin(String path) throws Exception {
        givenCurrentUserHasRole(Role.USER);

        mockMvc.perform(get(path).with(user("regular")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(adminService);
    }

    @Test
    @DisplayName("an admin authority in the session is not enough when the stored role is USER")
    void ignoresAuthoritiesFromSession() throws Exception {
        givenCurrentUserHasRole(Role.USER);

        mockMvc.perform(get(STATS).with(user("former-admin").roles("ADMIN")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(adminService);
    }

    @Test
    @DisplayName("an admin gets the stats")
    void allowsAdmin() throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);
        when(adminService.getStats("Europe/Warsaw", 7)).thenReturn(AdminStatsResponse.builder()
                .users(18)
                .dailyWatches(List.of())
                .topTitles(List.of())
                .build());

        mockMvc.perform(get(STATS).param("zone", "Europe/Warsaw").param("days", "7").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users").value(18));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "91", "abc"})
    @DisplayName("a number of days out of range gets 400")
    void rejectsInvalidDays(String days) throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);

        mockMvc.perform(get(STATS).param("days", days).with(user("admin")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminService);
    }

    private void givenCurrentUserHasRole(Role role) {
        when(currentUserService.find()).thenReturn(Optional.of(User.builder().role(role).build()));
    }
}
