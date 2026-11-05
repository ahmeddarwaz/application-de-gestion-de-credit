package com.bcms.payment.controller;

import com.bcms.entity.ChargeClientele;
import com.bcms.payment.dto.OverdueInstallmentResponse;
import com.bcms.payment.service.RappelService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RappelController {

    private final RappelService rappelService;

    public RappelController(RappelService rappelService) {
        this.rappelService = rappelService;
    }

    @GetMapping("/advisor/overdue")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<Page<OverdueInstallmentResponse>> getAdvisorOverdueInstallments(
            @AuthenticationPrincipal ChargeClientele advisor,
            @RequestParam(required = false) Long creditId,
            @RequestParam(required = false) Long clientId,
            @PageableDefault(page = 0, size = 20) Pageable pageable) {
        return ResponseEntity.ok(
                rappelService.getAdvisorOverdueInstallments(advisor.getId(), creditId, clientId, pageable));
    }
}
