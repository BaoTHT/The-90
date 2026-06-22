package com.the90.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class TableConflictException extends RuntimeException {
    public TableConflictException(String message) {
        super(message);
    }
}
