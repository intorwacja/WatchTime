package com.intor.watchtime.service.auth;

import com.intor.watchtime.service.UserService;
import com.intor.watchtime.service.auth.validation.LoginCheck;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@NullMarked
@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    private final UserService userService;
    private final List<LoginCheck> loginChecks;

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) {
        OidcUser oidcUser = Objects.requireNonNull(super.loadUser(userRequest));
        loginChecks.forEach(check -> check.verify(oidcUser));
        userService.provision(oidcUser);
        return oidcUser;
    }
}
