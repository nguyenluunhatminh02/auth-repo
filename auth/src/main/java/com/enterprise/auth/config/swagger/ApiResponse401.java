package com.enterprise.auth.config.swagger;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import com.enterprise.auth.dto.response.ErrorResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Common API response for unauthorized requests (401).
 * Use this annotation to avoid repeating the 401 response definition.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(
    responseCode = "401",
    description = "Unauthorized - Invalid or missing authentication token",
    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))
)
public @interface ApiResponse401 {
}
