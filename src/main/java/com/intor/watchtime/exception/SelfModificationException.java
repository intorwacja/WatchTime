package com.intor.watchtime.exception;

public class SelfModificationException extends RuntimeException {
    public SelfModificationException() {
        super("You cannot perform this action on your own account");
    }
}
