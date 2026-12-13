package com.ticketblitz.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ticketblitz.common.trace.TraceConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.MDC;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private boolean success;
    private String message;
    private T data;
    private String errorCode;
    private Map<String, String> fieldErrors;
    private String traceId;
    private Instant timestamp;

    public static <T> ApiResponse<T> ok(T data) {
        return ok("Success", data);
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .traceId(MDC.get(TraceConstants.MDC_TRACE_ID_KEY))
                .timestamp(Instant.now())
                .build();
    }

    public static <T> ApiResponse<T> error(String errorCode, String message) {
        return error(errorCode, message, null);
    }

    public static <T> ApiResponse<T> error(String errorCode, String message, Map<String, String> fieldErrors) {
        return ApiResponse.<T>builder()
                .success(false)
                .errorCode(errorCode)
                .message(message)
                .fieldErrors(fieldErrors)
                .traceId(MDC.get(TraceConstants.MDC_TRACE_ID_KEY))
                .timestamp(Instant.now())
                .build();
    }
}
