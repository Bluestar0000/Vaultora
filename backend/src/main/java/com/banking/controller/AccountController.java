package com.banking.controller;

import com.banking.dto.AccountResponse;
import com.banking.dto.OpenAccountRequest;
import com.banking.security.AccountAccess;
import com.banking.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;
    private final AccountAccess accountAccess;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse open(@AuthenticationPrincipal Jwt jwt,
                                @Valid @RequestBody OpenAccountRequest request) {
        accountAccess.checkCustomer(jwt, request.customerId());
        return accountService.open(request);
    }

    @GetMapping("/{id}")
    public AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        accountAccess.checkAccount(jwt, id);
        return accountService.get(id);
    }

    @GetMapping("/mine")
    public List<AccountResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        Long customerId = accountAccess.customerId(jwt);
        return customerId == null ? List.of() : accountService.listForCustomer(customerId);
    }
}