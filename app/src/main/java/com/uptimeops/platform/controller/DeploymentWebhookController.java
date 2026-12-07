
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.DeploymentResponse;
import com.uptimeops.platform.dto.DeploymentWebhookRequest;

import com.uptimeops.platform.service.DeploymentLifecycleService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/deployments/webhook")
public class DeploymentWebhookController {

    private final DeploymentLifecycleService lifecycleService;

    public DeploymentWebhookController(
            DeploymentLifecycleService lifecycleService) {

        this.lifecycleService = lifecycleService;
    }

    @PostMapping
    public ResponseEntity<DeploymentResponse> processWebhook(

            @Valid @RequestBody DeploymentWebhookRequest request) {

        return ResponseEntity.ok(
                lifecycleService.processWebhook(request)
        );
    }
}
