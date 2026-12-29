package com.intor.watchtime.controller;

import com.intor.watchtime.config.auth.SecurityConfig;
import com.intor.watchtime.dto.response.AdminStatsResponse;
import com.intor.watchtime.dto.response.AdminUserPageResponse;
import com.intor.watchtime.entity.Role;
import com.intor.watchtime.entity.SignInMethod;
import com.intor.watchtime.entity.User;
import com.intor.watchtime.exception.IdentityProviderException;
import com.intor.watchtime.exception.InvalidRequestException;
import com.intor.watchtime.exception.ResourceNotFoundException;
import com.intor.watchtime.exception.SelfModificationException;
import com.intor.watchtime.service.AdminService;
import com.intor.watchtime.service.CurrentUserService;
import com.intor.watchtime.service.UserFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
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
    private static final String USERS = "/api/v1/admin/users";
    private static final UUID USER_ID = UUID.fromString("7f1c2c1e-6a53-4a3e-9d0b-1f2f3a4b5c6d");
    private static final String USER = USERS + "/" + USER_ID;
    private static final String ROLE = USER + "/role";
    private static final String BLOCKED = USER + "/blocked";
    private static final String SESSIONS = USER + "/sessions";
    private static final String PASSWORD_RESET = USER + "/password-reset";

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

    @Test
    @DisplayName("the user list passes the query, filter and paging on")
    void listsUsers() throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);
        when(adminService.getUsers(eq("jan"), eq(UserFilter.BLOCKED), any())).thenReturn(userPage());

        mockMvc.perform(get(USERS)
                        .param("query", "jan")
                        .param("filter", "BLOCKED")
                        .param("page", "2")
                        .param("size", "10")
                        .param("sort", "name,asc")
                        .with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(USER_ID.toString()))
                .andExpect(jsonPath("$.items[0].blocked").value(true))
                .andExpect(jsonPath("$.items[0].signInMethod").value("PASSWORD"))
                .andExpect(jsonPath("$.counts.blocked").value(1));

        Pageable pageable = capturePageable("jan", UserFilter.BLOCKED);
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "name"));
    }

    @Test
    @DisplayName("the user list without parameters shows everyone, newest first")
    void listsUsersWithDefaults() throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);
        when(adminService.getUsers(any(), any(), any())).thenReturn(userPage());

        mockMvc.perform(get(USERS).with(user("admin")))
                .andExpect(status().isOk());

        assertThat(capturePageable("", UserFilter.ALL).getSort())
                .isEqualTo(Sort.by(Sort.Direction.DESC, "joined"));
    }

    @Test
    @DisplayName("an unknown user filter gets 400")
    void rejectsUnknownFilter() throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);

        mockMvc.perform(get(USERS).param("filter", "DELETED").with(user("admin")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminService);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("userActions")
    @DisplayName("not signed in user cannot run user actions")
    void rejectsAnonymousUserAction(HttpMethod method, String path, String body) throws Exception {
        when(currentUserService.find()).thenReturn(Optional.empty());

        mockMvc.perform(action(method, path, body).with(csrf()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(adminService);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("userActions")
    @DisplayName("a signed-in user who is not an admin cannot run user actions")
    void rejectsNonAdminUserAction(HttpMethod method, String path, String body) throws Exception {
        givenCurrentUserHasRole(Role.USER);

        mockMvc.perform(action(method, path, body).with(user("regular")).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(adminService);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("userActions")
    @DisplayName("an admin without a CSRF token cannot run user actions")
    void rejectsUserActionWithoutCsrf(HttpMethod method, String path, String body) throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);

        mockMvc.perform(action(method, path, body).with(user("admin")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(adminService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"USER", "ADMIN"})
    @DisplayName("an admin changes the role")
    void updatesRole(Role role) throws Exception {
        performAsAdmin(HttpMethod.PUT, ROLE, "{\"role\":\"" + role + "\"}", 204);

        verify(adminService).updateRole(USER_ID, role);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("an admin blocks and unblocks a user")
    void updatesBlocked(boolean blocked) throws Exception {
        performAsAdmin(HttpMethod.PUT, BLOCKED, "{\"blocked\":" + blocked + "}", 204);

        verify(adminService).updateBlocked(USER_ID, blocked);
    }

    @Test
    @DisplayName("an admin signs a user out everywhere")
    void signsOutEverywhere() throws Exception {
        performAsAdmin(HttpMethod.DELETE, SESSIONS, "", 204);

        verify(adminService).signOutEverywhere(USER_ID);
    }

    @Test
    @DisplayName("an admin forces a password reset")
    void forcesPasswordReset() throws Exception {
        performAsAdmin(HttpMethod.POST, PASSWORD_RESET, "", 204);

        verify(adminService).forcePasswordReset(USER_ID);
    }

    @Test
    @DisplayName("an admin deletes a user")
    void deletesUser() throws Exception {
        performAsAdmin(HttpMethod.DELETE, USER, "", 204);

        verify(adminService).deleteUser(USER_ID);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("invalidBodies")
    @DisplayName("a missing or unknown value in the body gets 400")
    void rejectsInvalidBody(String path, String body) throws Exception {
        performAsAdmin(HttpMethod.PUT, path, body, 400);

        verifyNoInteractions(adminService);
    }

    @Test
    @DisplayName("a user id that is not a UUID gets 400")
    void rejectsMalformedUserId() throws Exception {
        performAsAdmin(HttpMethod.DELETE, USERS + "/not-a-uuid", "", 400);

        verifyNoInteractions(adminService);
    }

    @ParameterizedTest(name = "{1}: {0}")
    @MethodSource("serviceFailures")
    @DisplayName("a failure in the service is mapped to the right status")
    void mapsServiceFailures(RuntimeException failure, int expectedStatus) throws Exception {
        doThrow(failure).when(adminService).forcePasswordReset(USER_ID);

        performAsAdmin(HttpMethod.POST, PASSWORD_RESET, "", expectedStatus);
    }

    private static Stream<Arguments> userActions() {
        return Stream.of(
                arguments(HttpMethod.PUT, ROLE, "{\"role\":\"ADMIN\"}"),
                arguments(HttpMethod.PUT, BLOCKED, "{\"blocked\":true}"),
                arguments(HttpMethod.DELETE, SESSIONS, ""),
                arguments(HttpMethod.POST, PASSWORD_RESET, ""),
                arguments(HttpMethod.DELETE, USER, ""));
    }

    private static Stream<Arguments> invalidBodies() {
        return Stream.of(
                arguments(ROLE, "{}"),
                arguments(ROLE, "{\"role\":\"OWNER\"}"),
                arguments(BLOCKED, "{}"),
                arguments(BLOCKED, "{\"blocked\":\"maybe\"}"));
    }

    private static Stream<Arguments> serviceFailures() {
        return Stream.of(
                arguments(new InvalidRequestException("This user is blocked and cannot sign in"), 400),
                arguments(new ResourceNotFoundException("User", USER_ID), 404),
                arguments(new SelfModificationException(), 409),
                arguments(new IdentityProviderException("Auth0 error: 500"), 502),
                arguments(new OAuth2AuthorizationException(new OAuth2Error("access_denied")), 502),
                arguments(new ResourceAccessException("Connection refused"), 502));
    }

    private static MockHttpServletRequestBuilder action(HttpMethod method, String path, String body) {
        return request(method, path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static AdminUserPageResponse userPage() {
        return new AdminUserPageResponse(
                List.of(new AdminUserPageResponse.AdminUserResponse(
                        USER_ID, "Jan", "jan@example.com", null, Role.USER, true,
                        SignInMethod.PASSWORD, null, null, 0, 0)),
                0, 20, 1,
                new AdminUserPageResponse.FilterCounts(1, 0, 1));
    }

    private void performAsAdmin(HttpMethod method, String path, String body, int expectedStatus) throws Exception {
        givenCurrentUserHasRole(Role.ADMIN);

        mockMvc.perform(action(method, path, body).with(user("admin")).with(csrf()))
                .andExpect(status().is(expectedStatus));
    }

    private Pageable capturePageable(String query, UserFilter filter) {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(adminService).getUsers(eq(query), eq(filter), pageable.capture());
        return pageable.getValue();
    }

    private void givenCurrentUserHasRole(Role role) {
        when(currentUserService.find()).thenReturn(Optional.of(User.builder().role(role).build()));
    }
}
