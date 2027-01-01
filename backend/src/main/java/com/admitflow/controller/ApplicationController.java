
package com.admitflow.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.admitflow.application.ApplicationService;
import com.admitflow.application.ApplicantAllocationResultService;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;
    private final ApplicantAllocationResultService resultService;

    public ApplicationController(
            ApplicationService applicationService,
            ApplicantAllocationResultService resultService) {

        this.applicationService = applicationService;
        this.resultService = resultService;
    }

    @GetMapping("/{applicationId}")
    public Map<String, Object> getApplication(
            @PathVariable UUID applicationId,
            @RequestAttribute("institutionId") UUID institutionId) {

        return applicationService.getApplication(
                institutionId,
                applicationId
        );
    }

    @GetMapping("/{applicationId}/results")
    public List<Map<String, Object>> getAllocationResults(
            @PathVariable UUID applicationId,
            @RequestAttribute("institutionId") UUID institutionId) {

        return resultService.getApprovedResults(
                institutionId,
                applicationId
        );
    }
}
