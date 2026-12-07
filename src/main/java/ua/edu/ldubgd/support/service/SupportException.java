package ua.edu.ldubgd.support.service;

import org.springframework.http.HttpStatus;

public class SupportException extends RuntimeException {
    private final HttpStatus status;

    private SupportException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public static SupportException missing(String message) {
        return new SupportException(HttpStatus.NOT_FOUND, message);
    }

    public static SupportException conflict(String message) {
        return new SupportException(HttpStatus.CONFLICT, message);
    }

    public static SupportException invalid(String message) {
        return new SupportException(HttpStatus.BAD_REQUEST, message);
    }
}
