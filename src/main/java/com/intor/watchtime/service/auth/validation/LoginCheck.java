package com.intor.watchtime.service.auth.validation;

import com.intor.watchtime.exception.LoginDeniedException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

public interface LoginCheck {

    /** Throws {@link LoginDeniedException} when the user must not be let in. */
    void verify(OidcUser user);
}
