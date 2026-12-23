package com.intor.watchtime.exception;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

public class LoginDeniedException extends OAuth2AuthenticationException {

    public LoginDeniedException(String code) {
        super(new OAuth2Error(code));
    }

    public String getCode() {
        return getError().getErrorCode();
    }
}
