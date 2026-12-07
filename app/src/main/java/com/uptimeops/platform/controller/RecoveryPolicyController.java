package com.uptimeops.platform.controller;

import com.uptimeops.platform.service.ApplicationService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/recovery-policy")
public class RecoveryPolicyController {

    private final ApplicationService applicationService;

    public RecoveryPolicyController(
            ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/{appName}")
    public Map<String, Boolean> getRecoveryPolicy(
            @PathVariable String appName) {

        return Map.of(
                "enabled",
                applicationService.isAutoRecoveryAllowed(appName));
    }
}
