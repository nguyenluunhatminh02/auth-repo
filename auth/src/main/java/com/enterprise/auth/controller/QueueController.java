package com.enterprise.auth.controller;

import com.enterprise.auth.dto.response.QueuePositionResponse;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.QueueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for the virtual queue system.
 * Manages queue entry/exit and position queries for high-demand events.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/queue")
@RequiredArgsConstructor
@SecurityRequirement(name = "Bearer Authentication")
@Tag(name = "Queue", description = "Virtual queue management for high-demand events")
public class QueueController {

    private final QueueService queueService;
    private final UserRepository userRepository;

    @PostMapping("/join/{eventId}")
    @Operation(summary = "Join queue", description = "Join the virtual queue for a high-demand event")
    public ResponseEntity<QueuePositionResponse> joinQueue(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(queueService.joinQueue(eventId, user));
    }

    @GetMapping("/position/{eventId}")
    @Operation(summary = "Get queue position", description = "Check your current position in the queue")
    public ResponseEntity<QueuePositionResponse> getPosition(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
        return ResponseEntity.ok(queueService.getQueuePosition(eventId, user));
    }

    @GetMapping("/token/{queueToken}")
    @Operation(summary = "Check queue token", description = "Validate a queue token status")
    public ResponseEntity<QueuePositionResponse> checkToken(@PathVariable String queueToken) {
        return ResponseEntity.ok(queueService.getPositionByToken(queueToken));
    }
}
