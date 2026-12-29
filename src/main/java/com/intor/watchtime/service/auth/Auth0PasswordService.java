package com.intor.watchtime.service.auth;

import com.intor.watchtime.config.auth.Auth0Client;
import com.intor.watchtime.config.auth.Auth0ManagementClient;
import com.intor.watchtime.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class Auth0PasswordService {

    private static final String PASSWORD_CONNECTION = "Username-Password-Authentication";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Auth0Client auth0Client;
    private final Auth0ManagementClient auth0ManagementClient;

    @Value("${spring.security.oauth2.client.registration.auth0.client-id}")
    private String auth0ClientId;

    public void invalidatePassword(User user) {
        auth0ManagementClient.updatePassword(user.getSubject(),
                new Auth0ManagementClient.UpdatePasswordRequest(randomPassword(), PASSWORD_CONNECTION));
    }

    public void sendResetEmail(User user) {
        auth0Client.sendPasswordReset(new Auth0Client.PasswordResetRequest(
                auth0ClientId, user.getEmail(), PASSWORD_CONNECTION));
    }

    private static String randomPassword() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + "aA1!";  // Postfix to satisfy password policies
    }
}
