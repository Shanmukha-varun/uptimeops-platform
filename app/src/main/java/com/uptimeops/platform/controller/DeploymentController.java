
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.DeploymentRequest;
import com.uptimeops.platform.dto.DeploymentResponse;

import com.uptimeops.platform.service.DeploymentService;
import com.uptimeops.platform.service.DeploymentWorkflowService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DeploymentController {

    private final DeploymentService deploymentService;

    private final DeploymentWorkflowService workflowService;

    public DeploymentController(
            DeploymentService deploymentService,
            DeploymentWorkflowService workflowService) {

        this.deploymentService = deploymentService;
        this.workflowService = workflowService;
    }

    // Create deployment and submit it to Jenkins

    @PostMapping("/deployments")
    public ResponseEntity<DeploymentResponse> createDeployment(

            @Valid @RequestBody DeploymentRequest request) {

        DeploymentResponse response =
                workflowService.deployApplication(request);

        return ResponseEntity

                .status(HttpStatus.CREATED)

                .body(response);
    }

    // Retrieve all recent deployments

    @GetMapping("/deployments")
    public ResponseEntity<List<DeploymentResponse>>
            getAllDeployments() {

        return ResponseEntity.ok(

                deploymentService.getAllDeployments()
        );
    }

    // Retrieve deployment by database ID

    @GetMapping("/deployments/{id}")
    public ResponseEntity<DeploymentResponse>
            getDeploymentById(

                    @PathVariable Long id) {

        return ResponseEntity.ok(

                deploymentService.getDeploymentById(id)
        );
    }

    // Retrieve deployment by unique request ID

    @GetMapping("/deployments/request/{requestId}")
    public ResponseEntity<DeploymentResponse>
            getDeploymentByRequestId(

                    @PathVariable String requestId) {

        return ResponseEntity.ok(

                deploymentService
                        .getDeploymentByRequestId(requestId)
        );
    }

    // Retrieve deployment history for an application

    @GetMapping("/applications/{id}/deployments")
    public ResponseEntity<List<DeploymentResponse>>
            getApplicationDeployments(

                    @PathVariable Long id) {

        return ResponseEntity.ok(

                deploymentService
                        .getApplicationDeployments(id)
        );
    }
}
