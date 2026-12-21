package com.greenpulse.controller;

import com.greenpulse.service.DockerIntelligenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/docker")
public class DockerController {

    private final DockerIntelligenceService dockerService;

    public DockerController(DockerIntelligenceService dockerService) {
        this.dockerService = dockerService;
    }

    public record ContainerActionRequest(
            String action,
            Double newMemoryLimitMb,
            boolean explicitProductionAuthorization
    ) {}

    @GetMapping("/containers")
    public ResponseEntity<List<Map<String, Object>>> listContainers() {
        return ResponseEntity.ok(dockerService.listContainersWithIntelligence());
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> checkStatus() {
        return ResponseEntity.ok(dockerService.checkConnectionStatus());
    }

    @PostMapping("/sync")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<Map<String, Object>> sync() {
        return ResponseEntity.ok(dockerService.syncFromDockerEngine());
    }

    @PostMapping("/containers/{id}/action")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER')")
    public ResponseEntity<Map<String, Object>> containerAction(@PathVariable Long id,
                                                               @RequestBody ContainerActionRequest req,
                                                               Authentication auth) {
        return ResponseEntity.ok(dockerService.performContainerAction(
                id, req.action(), req.newMemoryLimitMb(), req.explicitProductionAuthorization(), auth.getName()
        ));
    }
}
