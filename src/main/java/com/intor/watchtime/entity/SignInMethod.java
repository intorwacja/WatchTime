package com.intor.watchtime.entity;

public enum SignInMethod {
    GOOGLE, APPLE, PASSWORD, OTHER;

    public static SignInMethod from(String subject) {
        return switch (subject.split("\\|", 2)[0]) {
            case "google-oauth2" -> GOOGLE;
            case "apple" -> APPLE;
            case "auth0" -> PASSWORD;
            default -> OTHER;
        };
    }
}
