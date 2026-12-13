package com.ticketblitz.common.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {

    VALIDATION_ERROR(400, "Validation failed"),
    BAD_REQUEST(400, "Bad request"),
    UNAUTHORIZED(401, "Unauthorized"),
    FORBIDDEN(403, "Forbidden"),
    RESOURCE_NOT_FOUND(404, "Resource not found"),
    CONFLICT(409, "Resource conflict"),
    SEAT_ALREADY_LOCKED(409, "Seat is currently held by another user"),
    SEAT_ALREADY_SOLD(409, "Seat has already been sold"),
    SEAT_HOLD_EXPIRED(410, "Seat hold has expired"),
    INSUFFICIENT_BALANCE(400, "Insufficient wallet balance"),
    INVALID_WEBHOOK_SIGNATURE(401, "Invalid webhook signature"),
    RATE_LIMIT_EXCEEDED(429, "Too many requests"),
    INTERNAL_ERROR(500, "Internal server error");

    private final int httpStatus;
    private final String defaultMessage;

    ErrorCode(int httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }
}
