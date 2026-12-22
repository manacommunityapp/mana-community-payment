package com.manacommunity.payment.controller;

import com.manacommunity.common.dto.ApiResponse;
import com.manacommunity.common.transaction.dto.PaymentIntentResponse;
import com.manacommunity.common.transaction.dto.RefundRequest;
import com.manacommunity.common.transaction.dto.RefundResult;
import com.manacommunity.common.user.security.UserPrincipal;
import com.manacommunity.payment.security.PaymentTenantSupport;
import com.manacommunity.payment.service.PaymentIntentService;
import com.manacommunity.payment.service.PaymentRefundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/payments/refunds")
@RequiredArgsConstructor
public class PaymentRefundController {

    private final PaymentRefundService refundService;
    private final PaymentIntentService intentService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RefundResult>> requestRefund(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RefundRequest request) {
        PaymentIntentResponse intent = intentService.getIntent(request.getIntentId());
        PaymentTenantSupport.assertIntentAccess(principal, intent);
        log.info("[API] Refund requested for intent: {}, amount: {}",
                request.getIntentId(), request.getRefundAmount());
        RefundResult result = refundService.processRefund(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Refund initiated successfully", result));
    }

    @GetMapping("/{refundId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RefundResult>> getRefund(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String refundId) {
        RefundResult result = refundService.getRefund(refundId);
        PaymentIntentResponse intent = intentService.getIntent(result.getIntentId());
        PaymentTenantSupport.assertIntentAccess(principal, intent);
        return ResponseEntity.ok(ApiResponse.success("Refund retrieved", result));
    }

    @GetMapping("/intent/{intentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RefundResult>>> getRefundsForIntent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String intentId) {
        PaymentIntentResponse intent = intentService.getIntent(intentId);
        PaymentTenantSupport.assertIntentAccess(principal, intent);
        List<RefundResult> results = refundService.getRefundsForIntent(intentId);
        return ResponseEntity.ok(ApiResponse.success("Refunds retrieved for intent", results));
    }
}
