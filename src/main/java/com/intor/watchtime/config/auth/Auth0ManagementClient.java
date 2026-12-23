package com.intor.watchtime.config.auth;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.PatchExchange;

public interface Auth0ManagementClient {

    @PatchExchange("/api/v2/users/{id}")
    void updatePassword(@PathVariable String id, @RequestBody UpdatePasswordRequest request);

    @DeleteExchange("/api/v2/users/{subject}")
    void deleteUser(@PathVariable String subject);

    record UpdatePasswordRequest(String password, String connection) {
    }
}
