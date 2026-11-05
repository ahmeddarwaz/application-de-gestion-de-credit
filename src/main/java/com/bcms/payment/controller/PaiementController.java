package com.bcms.payment.controller;

import com.bcms.entity.ChargeClientele;
import com.bcms.payment.dto.PaymentRegistrationRequest;
import com.bcms.payment.dto.PaymentResponse;
import com.bcms.payment.service.PaiementService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaiementController {

    private final PaiementService paiementService;

    public PaiementController(PaiementService paiementService) {
        this.paiementService = paiementService;
    }

    @PostMapping("/register")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<PaymentResponse> registerPayment(
            @AuthenticationPrincipal ChargeClientele advisor,
            @Valid @RequestBody PaymentRegistrationRequest request) {
        return ResponseEntity.ok(paiementService.registerPayment(advisor.getId(), request));
    }
}
