
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.ApplicationRequest;
import com.uptimeops.platform.dto.ApplicationResponse;
import com.uptimeops.platform.service.ApplicationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.uptimeops.platform.dto.MonitoringRequest;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(
            ApplicationService applicationService) {

        this.applicationService = applicationService;
    }

    // Register a new application
    @PostMapping
    public ResponseEntity<ApplicationResponse> registerApplication(

            @Valid @RequestBody ApplicationRequest request) {

        ApplicationResponse response =
                applicationService.registerApplication(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Retrieve all registered applications
    @GetMapping
    public ResponseEntity<List<ApplicationResponse>>
            getAllApplications() {

        return ResponseEntity.ok(
                applicationService.getAllApplications()
        );
    }

    // Retrieve a specific application
    @GetMapping("/{id}")
    public ResponseEntity<ApplicationResponse>
            getApplicationById(

                @PathVariable Long id) {

        return ResponseEntity.ok(
                applicationService.getApplicationById(id)
        );
    }


@PutMapping("/{id}/monitoring")
public ResponseEntity<ApplicationResponse> updateMonitoring(

        @PathVariable Long id,

        @Valid @RequestBody MonitoringRequest request) {

    return ResponseEntity.ok(
            applicationService.updateMonitoring(
                    id,
                    request.enabled()
            )
    );
}


    @PutMapping("/{id}/auto-recovery")
    public ResponseEntity<ApplicationResponse> updateAutoRecovery(
            @PathVariable Long id,
            @Valid @RequestBody MonitoringRequest request) {

        return ResponseEntity.ok(
                applicationService.updateAutoRecovery(
                        id, request.enabled()));
    }
    @DeleteMapping("/{id}")
public ResponseEntity<Void> removeApplication(
        @PathVariable Long id) {

    applicationService.removeApplication(id);

    return ResponseEntity.noContent().build();
}

}
