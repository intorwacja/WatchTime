package com.intor.watchtime.config.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;

public interface Auth0Client {

    @PostExchange("/dbconnections/change_password")
    void sendPasswordReset(@RequestBody PasswordResetRequest request);

    record PasswordResetRequest(@JsonProperty("client_id") String clientId, String email, String connection) {
    }
}
