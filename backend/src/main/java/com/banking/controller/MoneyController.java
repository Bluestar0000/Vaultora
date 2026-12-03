package com.banking.controller;

import com.banking.dto.AccountResponse;
import com.banking.dto.AmountRequest;
import com.banking.dto.TransferRequest;
import com.banking.security.AccountAccess;
import com.banking.service.MoneyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.banking.service.AccountService;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class MoneyController {

    private final MoneyService moneyService;
    private final AccountAccess accountAccess;
    private final AccountService accountService;

    @PostMapping("/{id}/deposit")
    public AccountResponse deposit(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody AmountRequest request) {
        accountAccess.checkAccount(jwt, id);
        return moneyService.deposit(id, request.amount());
    }

    @PostMapping("/{id}/withdraw")
    public AccountResponse withdraw(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @Valid @RequestBody AmountRequest request) {
        accountAccess.checkAccount(jwt, id);
        return moneyService.withdraw(id, request.amount());
    }

    @PostMapping("/transfer")
    public AccountResponse transfer(@AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody TransferRequest request) {
        accountAccess.checkAccount(jwt, request.fromAccountId());  
        Long toId = accountService.idByAccountNumber(request.toAccountNumber());
        return moneyService.transfer(request.fromAccountId(), toId, request.amount());
    }
}