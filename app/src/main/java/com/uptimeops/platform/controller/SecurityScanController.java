
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.SecurityScanRequest;
import com.uptimeops.platform.dto.SecurityScanResponse;
import com.uptimeops.platform.service.SecurityScanService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SecurityScanController {

    private final SecurityScanService scanService;

    public SecurityScanController(
            SecurityScanService scanService) {

        this.scanService = scanService;
    }

    @PostMapping("/security-scans/webhook")
    public SecurityScanResponse recordScan(

            @Valid @RequestBody SecurityScanRequest request) {

        return scanService.recordScan(request);
    }

    @GetMapping("/security-scans")
    public List<SecurityScanResponse> getAllScans() {

        return scanService.getAllScans();
    }

    @GetMapping("/deployments/{id}/security-scans")
    public List<SecurityScanResponse> getDeploymentScans(
            @PathVariable Long id) {

        return scanService.getDeploymentScans(id);
    }
}
