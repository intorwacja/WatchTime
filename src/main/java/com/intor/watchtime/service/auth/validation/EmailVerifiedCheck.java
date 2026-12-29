package com.intor.watchtime.service.auth.validation;

import com.intor.watchtime.exception.LoginDeniedException;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class EmailVerifiedCheck implements LoginCheck {

    @Override
    public void verify(OidcUser user) {
        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new LoginDeniedException("email_not_verified");
        }
    }
}