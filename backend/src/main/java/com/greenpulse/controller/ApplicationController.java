package com.greenpulse.controller;

import com.greenpulse.model.ApplicationEntity;
import com.greenpulse.repository.ApplicationRepository;
import com.greenpulse.service.AuditLogService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationRepository appRepo;
    private final AuditLogService auditLogService;

    public ApplicationController(ApplicationRepository appRepo, AuditLogService auditLogService) {
        this.appRepo = appRepo;
        this.auditLogService = auditLogService;
    }

    public record CreateApplicationRequest(
            @NotBlank String name,
            @NotBlank String code,
            String description,
            @NotBlank String ownerTeam,
            String techStack,
            String criticality
    ) {}

    @GetMapping
    public ResponseEntity<List<ApplicationEntity>> list() {
        return ResponseEntity.ok(appRepo.findAll());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','DEVOPS_ENGINEER','DEVELOPER')")
    public ResponseEntity<ApplicationEntity> create(@RequestBody CreateApplicationRequest req) {
        ApplicationEntity app = new ApplicationEntity();
        app.setName(req.name().trim());
        app.setCode(req.code().trim().toLowerCase());
        app.setDescription(req.description());
        app.setOwnerTeam(req.ownerTeam().trim());
        app.setTechStack(req.techStack());
        app.setCriticality(req.criticality() != null ? req.criticality().toUpperCase() : "STANDARD");
        ApplicationEntity saved = appRepo.save(app);
        auditLogService.log("APPLICATION_CREATED", "APPLICATION", String.valueOf(saved.getId()), "Registered " + saved.getName());
        return ResponseEntity.ok(saved);
    }
}
