package com.intor.watchtime.service.auth;

import com.intor.watchtime.service.UserService;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.Objects;

@NullMarked
@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    public static final String EMAIL_NOT_VERIFIED = "email_not_verified";

    private final UserService userService;

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) {
        OidcUser oidcUser = Objects.requireNonNull(super.loadUser(userRequest));
        if (!Boolean.TRUE.equals(oidcUser.getEmailVerified())) {
            throw new OAuth2AuthenticationException(EMAIL_NOT_VERIFIED);
        }
        userService.provision(oidcUser);
        return oidcUser;
    }
}
