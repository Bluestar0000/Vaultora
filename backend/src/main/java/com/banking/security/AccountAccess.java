package com.banking.security;

import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AccountAccess {

    private final AccountRepository accountRepository;

    private boolean isAdmin(Jwt jwt) {
        return "ADMIN".equals(jwt.getClaimAsString("role"));
    }

    private Long customerId(Jwt jwt) {
        Number n = jwt.getClaim("customerId");
        return n == null ? null : n.longValue();
    }

    /** The caller must own the account (admins may access any). Otherwise: 404, so nothing leaks. */
    @Transactional(readOnly = true)
    public void checkAccount(Jwt jwt, Long accountId) {
        if (isAdmin(jwt)) {
            return;
        }
        Long owner = customerId(jwt);
        if (owner == null || !accountRepository.existsByIdAndCustomer_Id(accountId, owner)) {
            throw new NotFoundException("Account not found");
        }
    }

    public void checkCustomer(Jwt jwt, Long customerId) {
        if (isAdmin(jwt)) {
            return;
        }
        if (!customerId.equals(customerId(jwt))) {
            throw new BusinessException("You can only open accounts for yourself");
        }
    }
}