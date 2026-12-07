
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.RecoveryResponse;
import com.uptimeops.platform.dto.RecoveryWebhookRequest;
import com.uptimeops.platform.service.RecoveryService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RecoveryController {

    private final RecoveryService recoveryService;

    public RecoveryController(
            RecoveryService recoveryService) {

        this.recoveryService = recoveryService;
    }

    @PostMapping("/incidents/recovery")
    public RecoveryResponse processRecovery(
            @Valid @RequestBody RecoveryWebhookRequest request) {

        return recoveryService.processRecovery(request);
    }

    @GetMapping("/recoveries")
    public List<RecoveryResponse> getAllRecoveries() {

        return recoveryService.getAllRecoveries();
    }

    @GetMapping("/incidents/{id}/recoveries")
    public List<RecoveryResponse> getIncidentRecoveries(
            @PathVariable Long id) {

        return recoveryService.getIncidentRecoveries(id);
    }
}
