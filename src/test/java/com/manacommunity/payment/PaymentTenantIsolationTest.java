package com.manacommunity.payment;

import com.manacommunity.common.exception.UnauthorizedActionException;
import com.manacommunity.common.model.Community;
import com.manacommunity.common.transaction.dto.EscrowReleaseRequest;
import com.manacommunity.common.transaction.dto.PaymentIntentRequest;
import com.manacommunity.common.transaction.dto.PaymentIntentResponse;
import com.manacommunity.common.transaction.dto.RefundRequest;
import com.manacommunity.common.transaction.enums.TransactionDomain;
import com.manacommunity.common.user.model.AppUser;
import com.manacommunity.common.user.security.UserPrincipal;
import com.manacommunity.payment.controller.EscrowController;
import com.manacommunity.payment.controller.PaymentAdminController;
import com.manacommunity.payment.controller.PaymentIntentController;
import com.manacommunity.payment.controller.PaymentRefundController;
import com.manacommunity.payment.repository.PaymentAuditLogRepository;
import com.manacommunity.payment.repository.PaymentIntentRepository;
import com.manacommunity.payment.service.EscrowReleaseService;
import com.manacommunity.payment.service.PaymentConfirmationService;
import com.manacommunity.payment.service.PaymentIntentService;
import com.manacommunity.payment.service.PaymentRefundService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentTenantIsolationTest {

    @Mock PaymentIntentService intentService;
    @Mock PaymentConfirmationService confirmationService;
    @Mock EscrowReleaseService escrowReleaseService;
    @Mock PaymentRefundService refundService;
    @Mock PaymentIntentRepository intentRepository;
    @Mock PaymentAuditLogRepository auditLogRepository;

    private UserPrincipal principal(long userId, long communityId, String role) {
        Community c = Community.builder().id(communityId).name("C" + communityId).type("APARTMENT").active(true).build();
        AppUser u = AppUser.builder().id(userId).email("u" + userId + "@mana.test").role(role).community(c).build();
        return new UserPrincipal(userId, u.getEmail(), "pw",
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), u);
    }

    @Test
    void paymentIntentAdminEscrowAndRefundRejectCrossCommunityAndNonOwner() {
        UserPrincipal residentC1 = principal(10L, 1L, "MEMBER");
        UserPrincipal neighborC1 = principal(11L, 1L, "MEMBER");
        UserPrincipal adminC1 = principal(1L, 1L, "COMMUNITY_ADMIN");

        PaymentIntentResponse intentInC2 = PaymentIntentResponse.builder()
                .intentId("PI_C2")
                .communityId(2L)
                .payerId(20L)
                .build();
        PaymentIntentResponse intentOfResidentInC1 = PaymentIntentResponse.builder()
                .intentId("PI_C1")
                .communityId(1L)
                .payerId(10L)
                .build();

        when(intentService.getIntent("PI_C2")).thenReturn(intentInC2);
        when(intentService.getIntent("PI_C1")).thenReturn(intentOfResidentInC1);

        PaymentIntentController intentCtrl = new PaymentIntentController(intentService, confirmationService);
        assertThatThrownBy(() -> intentCtrl.getPaymentIntent(residentC1, "PI_C2"))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThatThrownBy(() -> intentCtrl.getPaymentIntent(neighborC1, "PI_C1"))
                .isInstanceOf(UnauthorizedActionException.class);

        PaymentIntentRequest createCrossTenant = PaymentIntentRequest.builder()
                .domain(TransactionDomain.MARKETPLACE)
                .orderReferenceId("ORD-1")
                .communityId(2L)
                .payerId(99L)
                .amount(BigDecimal.TEN)
                .build();
        assertThatThrownBy(() -> intentCtrl.createPaymentIntent(residentC1, createCrossTenant))
                .isInstanceOf(UnauthorizedActionException.class);

        EscrowController escrowCtrl = new EscrowController(escrowReleaseService, intentService);
        assertThatThrownBy(() -> escrowCtrl.releaseEscrow(adminC1, "PI_C2", new EscrowReleaseRequest()))
                .isInstanceOf(UnauthorizedActionException.class);

        PaymentRefundController refundCtrl = new PaymentRefundController(refundService, intentService);
        RefundRequest refundReq = new RefundRequest();
        refundReq.setIntentId("PI_C1");
        refundReq.setRefundAmount(BigDecimal.ONE);
        assertThatThrownBy(() -> refundCtrl.requestRefund(neighborC1, refundReq))
                .isInstanceOf(UnauthorizedActionException.class);

        PaymentAdminController adminCtrl = new PaymentAdminController(intentRepository, auditLogRepository, intentService);
        assertThatThrownBy(() -> adminCtrl.getAnalytics(adminC1, 2L))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThatThrownBy(() -> adminCtrl.getAuditLogs(adminC1, "PI_C2"))
                .isInstanceOf(UnauthorizedActionException.class);

        // Admin querying without communityId gets pinned to own community (1L), never null/all
        when(intentRepository.searchTransactions(eq(1L), any(), any(), any())).thenReturn(Page.empty());
        adminCtrl.searchTransactions(adminC1, null, null, null, 0, 20);
        verify(intentRepository).searchTransactions(eq(1L), any(), any(), any());
    }
}
