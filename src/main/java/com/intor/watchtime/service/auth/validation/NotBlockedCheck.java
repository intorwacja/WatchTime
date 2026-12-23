package com.intor.watchtime.service.auth.validation;

import com.intor.watchtime.exception.LoginDeniedException;
import com.intor.watchtime.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

@Component
@Order(2)
@RequiredArgsConstructor
public class NotBlockedCheck implements LoginCheck {

    private final UserRepository userRepository;

    @Override
    public void verify(OidcUser user) {
        String issuer = user.getClaimAsString(IdTokenClaimNames.ISS);
        if (userRepository.existsBlocked(issuer, user.getSubject(), user.getEmail())) {
            throw new LoginDeniedException("user_blocked");
        }
    }
}
