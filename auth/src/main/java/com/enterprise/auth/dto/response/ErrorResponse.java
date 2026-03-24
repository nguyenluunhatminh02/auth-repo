package com.enterprise.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Error response DTO for consistent error handling.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Standard error response format")
public class ErrorResponse {

    @Schema(description = "Timestamp when the error occurred", example = "2024-01-15T10:30:00Z")
    private Instant timestamp;

    @Schema(description = "HTTP status code", example = "400")
    private int status;

    @Schema(description = "Error type", example = "Bad Request")
    private String error;

    @Schema(description = "Error message", example = "Invalid request parameters")
    private String message;

    @Schema(description = "Request path that caused the error", example = "/api/v1/auth/login")
    private String path;

    @Schema(description = "List of validation field errors")
    private List<FieldError> fieldErrors;

    @Schema(description = "Additional error details")
    private Map<String, Object> details;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Validation field error details")
    public static class FieldError {
        @Schema(description = "Field name that failed validation", example = "email")
        private String field;

        @Schema(description = "Validation error message", example = "Invalid email format")
        private String message;

        @Schema(description = "The rejected value that failed validation", example = "invalid-email")
        private Object rejectedValue;
    }

    public static ErrorResponse of(int status, String error, String message, String path) {
        return ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status)
                .error(error)
                .message(message)
                .path(path)
                .build();
    }

    public static ErrorResponse ofValidation(int status, String message, String path, List<FieldError> fieldErrors) {
        return ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status)
                .error("Validation Error")
                .message(message)
                .path(path)
                .fieldErrors(fieldErrors)
                .build();
    }
}
