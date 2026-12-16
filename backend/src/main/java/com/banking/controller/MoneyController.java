package com.banking.controller;

import com.banking.dto.AccountResponse;
import com.banking.dto.AmountRequest;
import com.banking.dto.TransferRequest;
import com.banking.security.AccountAccess;
import com.banking.service.AccountService;
import com.banking.service.IdempotencyService;
import com.banking.service.MoneyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import static com.banking.service.IdempotencyService.hash;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class MoneyController {

    private static final String KEY_HEADER = "Idempotency-Key";

    private final MoneyService moneyService;
    private final AccountService accountService;
    private final AccountAccess accountAccess;
    private final IdempotencyService idempotency;

    @PostMapping("/{id}/deposit")
    public AccountResponse deposit(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @RequestHeader(name = KEY_HEADER, required = false) String key,
                                   @Valid @RequestBody AmountRequest request) {
        accountAccess.checkAccount(jwt, id);
        return idempotency.run(jwt.getSubject(), key, hash("deposit", id, request.amount()),
                () -> moneyService.deposit(id, request.amount()));
    }

    @PostMapping("/{id}/withdraw")
    public AccountResponse withdraw(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @RequestHeader(name = KEY_HEADER, required = false) String key,
                                    @Valid @RequestBody AmountRequest request) {
        accountAccess.checkAccount(jwt, id);
        return idempotency.run(jwt.getSubject(), key, hash("withdraw", id, request.amount()),
                () -> moneyService.withdraw(id, request.amount()));
    }

    @PostMapping("/transfer")
    public AccountResponse transfer(@AuthenticationPrincipal Jwt jwt,
                                    @RequestHeader(name = KEY_HEADER, required = false) String key,
                                    @Valid @RequestBody TransferRequest request) {
        accountAccess.checkAccount(jwt, request.fromAccountId());   // only the SENDER must be yours
        String to = request.toAccountNumber().trim();
        return idempotency.run(jwt.getSubject(), key,
                hash("transfer", request.fromAccountId(), to, request.amount()),
                () -> moneyService.transfer(request.fromAccountId(),
                        accountService.idByAccountNumber(to), request.amount()));
    }
}