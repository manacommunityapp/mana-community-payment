package com.manacommunity.payment.security;

import com.manacommunity.common.exception.UnauthorizedActionException;
import com.manacommunity.common.transaction.dto.PaymentIntentResponse;
import com.manacommunity.common.user.security.UserPrincipal;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

public final class PaymentTenantSupport {

    private PaymentTenantSupport() {}

    public static UserPrincipal requirePrincipal(Object principal) {
        if (principal instanceof UserPrincipal up) {
            return up;
        }
        throw new UnauthorizedActionException("Authentication required");
    }

    public static boolean isSuperAdmin(UserPrincipal principal) {
        return hasRole(principal, "ROLE_SUPER_ADMIN");
    }

    public static boolean isAdmin(UserPrincipal principal) {
        return hasRole(principal, "ROLE_SUPER_ADMIN")
                || hasRole(principal, "ROLE_ADMIN")
                || hasRole(principal, "ROLE_COMMUNITY_ADMIN")
                || hasRole(principal, "ROLE_FINANCE_ADMIN");
    }

    public static Long resolveCommunityId(UserPrincipal principal) {
        UserPrincipal up = requirePrincipal(principal);
        if (up.getAppUser() != null && up.getAppUser().getCommunity() != null) {
            return up.getAppUser().getCommunity().getId();
        }
        return up.getCommunityId();
    }

    public static Long resolveScopedCommunityId(UserPrincipal principal, Long requestedCommunityId) {
        UserPrincipal up = requirePrincipal(principal);
        if (isSuperAdmin(up)) {
            return requestedCommunityId;
        }
        Long actorCommunityId = resolveCommunityId(up);
        if (actorCommunityId == null) {
            throw new UnauthorizedActionException("Community context required");
        }
        if (requestedCommunityId != null && !actorCommunityId.equals(requestedCommunityId)) {
            throw new UnauthorizedActionException("Access denied: cross-community payment access rejected");
        }
        return actorCommunityId;
    }

    public static void verifySameCommunity(UserPrincipal principal, Long recordCommunityId) {
        UserPrincipal up = requirePrincipal(principal);
        if (isSuperAdmin(up)) {
            return;
        }
        Long actorCommunityId = resolveCommunityId(up);
        if (actorCommunityId == null || !actorCommunityId.equals(recordCommunityId)) {
            throw new UnauthorizedActionException("Access denied: payment record belongs to another community");
        }
    }

    public static void assertIntentAccess(UserPrincipal principal, PaymentIntentResponse intent) {
        verifySameCommunity(principal, intent.getCommunityId());
        UserPrincipal up = requirePrincipal(principal);
        if (isAdmin(up)) {
            return;
        }
        if (intent.getPayerId() == null || !intent.getPayerId().equals(up.getId())) {
            throw new UnauthorizedActionException("Access denied: you do not own this payment intent");
        }
    }

    private static boolean hasRole(UserPrincipal principal, String role) {
        if (principal == null) return false;
        Collection<? extends GrantedAuthority> auths = principal.getAuthorities();
        if (auths != null) {
            for (GrantedAuthority ga : auths) {
                if (role.equalsIgnoreCase(ga.getAuthority())) {
                    return true;
                }
            }
        }
        return principal.getAppUser() != null
                && principal.getAppUser().getRole() != null
                && ("ROLE_" + principal.getAppUser().getRole()).equalsIgnoreCase(role);
    }
}
