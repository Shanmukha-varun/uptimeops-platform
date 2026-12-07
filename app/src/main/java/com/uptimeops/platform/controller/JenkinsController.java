
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.JenkinsConnectionResponse;

import com.uptimeops.platform.service.JenkinsClient;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jenkins")
public class JenkinsController {

    private final JenkinsClient jenkinsClient;

    public JenkinsController(
            JenkinsClient jenkinsClient) {

        this.jenkinsClient = jenkinsClient;
    }

    @GetMapping("/status")
    public ResponseEntity<JenkinsConnectionResponse>
            getJenkinsStatus() {

        return ResponseEntity.ok(
                jenkinsClient.checkConnection()
        );
    }
}
