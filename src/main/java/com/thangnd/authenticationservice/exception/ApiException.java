package com.thangnd.authenticationservice.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Ngoại lệ nghiệp vụ mang theo HTTP status để {@link GlobalExceptionHandler} chuẩn hoá response. */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    public static ApiException badGateway(String message) {
        return new ApiException(HttpStatus.BAD_GATEWAY, message);
    }
}
