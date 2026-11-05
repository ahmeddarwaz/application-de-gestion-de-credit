package com.bcms.payment.controller;

import com.bcms.entity.ChargeClientele;
import com.bcms.payment.dto.CreateReminderRequest;
import com.bcms.payment.dto.OverdueInstallmentResponse;
import com.bcms.payment.dto.ReminderResponse;
import com.bcms.payment.service.RappelService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    @PostMapping("/overdue/{installmentId}/reminders")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<ReminderResponse> createReminder(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long installmentId,
            @Valid @RequestBody CreateReminderRequest request) {
        return ResponseEntity.ok(
                rappelService.createReminder(advisor.getId(), installmentId, request));
    }
}
