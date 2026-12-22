package com.manacommunity.payment.controller;

import com.manacommunity.common.dto.ApiResponse;
import com.manacommunity.common.transaction.dto.PaymentIntentRequest;
import com.manacommunity.common.transaction.dto.PaymentIntentResponse;
import com.manacommunity.common.transaction.enums.TransactionDomain;
import com.manacommunity.common.user.security.UserPrincipal;
import com.manacommunity.payment.dto.ConfirmPaymentRequest;
import com.manacommunity.payment.security.PaymentTenantSupport;
import com.manacommunity.payment.service.PaymentConfirmationService;
import com.manacommunity.payment.service.PaymentIntentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/payments/intents")
@RequiredArgsConstructor
public class PaymentIntentController {

    private final PaymentIntentService intentService;
    private final PaymentConfirmationService confirmationService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentIntentResponse>> createPaymentIntent(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PaymentIntentRequest request) {
        PaymentTenantSupport.requirePrincipal(principal);
        Long scopedCommunityId = PaymentTenantSupport.resolveScopedCommunityId(principal, request.getCommunityId());
        request.setCommunityId(scopedCommunityId);
        if (!PaymentTenantSupport.isAdmin(principal)) {
            request.setPayerId(principal.getId());
        } else if (request.getPayerId() == null) {
            request.setPayerId(principal.getId());
        }
        log.info("[API] Create payment intent for domain: {}, order: {}",
                request.getDomain(), request.getOrderReferenceId());
        PaymentIntentResponse response = intentService.createIntent(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Payment intent created successfully", response));
    }

    @GetMapping("/{intentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentIntentResponse>> getPaymentIntent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String intentId) {
        PaymentIntentResponse response = intentService.getIntent(intentId);
        PaymentTenantSupport.assertIntentAccess(principal, response);
        return ResponseEntity.ok(ApiResponse.success("Payment intent retrieved", response));
    }

    @GetMapping("/domain/{domain}/reference/{referenceId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentIntentResponse>> getByDomainAndReference(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable TransactionDomain domain,
            @PathVariable String referenceId) {
        PaymentIntentResponse response = intentService.getByDomainAndReference(domain, referenceId);
        PaymentTenantSupport.assertIntentAccess(principal, response);
        return ResponseEntity.ok(ApiResponse.success("Payment intent retrieved", response));
    }

    @PostMapping("/{intentId}/confirm")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentIntentResponse>> confirmPayment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String intentId,
            @Valid @RequestBody ConfirmPaymentRequest request) {
        PaymentIntentResponse existing = intentService.getIntent(intentId);
        PaymentTenantSupport.assertIntentAccess(principal, existing);
        log.info("[API] Confirm payment for intent: {}", intentId);
        PaymentIntentResponse response = confirmationService.confirmPayment(intentId, request);
        return ResponseEntity.ok(ApiResponse.success("Payment confirmed successfully", response));
    }
}
