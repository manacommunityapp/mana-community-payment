package com.manacommunity.payment.controller;

import com.manacommunity.common.dto.ApiResponse;
import com.manacommunity.common.transaction.dto.EscrowReleaseRequest;
import com.manacommunity.common.transaction.dto.PaymentIntentResponse;
import com.manacommunity.common.user.security.UserPrincipal;
import com.manacommunity.payment.dto.EscrowReleaseResult;
import com.manacommunity.payment.security.PaymentTenantSupport;
import com.manacommunity.payment.service.EscrowReleaseService;
import com.manacommunity.payment.service.PaymentIntentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/payments/intents/{intentId}/escrow")
@RequiredArgsConstructor
public class EscrowController {

    private final EscrowReleaseService escrowReleaseService;
    private final PaymentIntentService intentService;

    @PostMapping("/release")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','COMMUNITY_ADMIN','FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<EscrowReleaseResult>> releaseEscrow(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String intentId,
            @Valid @RequestBody EscrowReleaseRequest request) {
        PaymentIntentResponse intent = intentService.getIntent(intentId);
        PaymentTenantSupport.verifySameCommunity(principal, intent.getCommunityId());
        log.info("[API] Requesting escrow release for intent: {}, verifiedBy: {}",
                intentId, request.getVerifiedBy());
        EscrowReleaseResult result = escrowReleaseService.releaseEscrow(intentId, request);
        return ResponseEntity.ok(ApiResponse.success("Escrow funds released successfully", result));
    }
}
