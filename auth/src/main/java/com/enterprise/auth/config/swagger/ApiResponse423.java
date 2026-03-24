package com.enterprise.auth.config.swagger;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.enterprise.auth.dto.response.ErrorResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Common API response for account locked (423).
 * Use this annotation to avoid repeating the 423 response definition.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(
    responseCode = "423",
    description = "Locked - Account is locked due to too many failed attempts",
    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))
)
public @interface ApiResponse423 {
}
