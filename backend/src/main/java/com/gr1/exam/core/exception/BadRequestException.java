package com.gr1.exam.core.exception;

import java.util.List;

public class BadRequestException extends RuntimeException {

    private final List<?> details;

    public BadRequestException(String message) {
        this(message, null);
    }

    public BadRequestException(String message, List<?> details) {
        super(message);
        this.details = details;
    }

    public List<?> getDetails() {
        return details;
    }
}
