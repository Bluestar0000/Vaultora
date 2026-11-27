package com.banking.controller;

import com.banking.dto.AccountResponse;
import com.banking.dto.AmountRequest;
import com.banking.service.MoneyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.banking.dto.TransferRequest;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class MoneyController {

    private final MoneyService moneyService;

    @PostMapping("/{id}/deposit")
    public AccountResponse deposit(@PathVariable Long id,
                                   @Valid @RequestBody AmountRequest request) {
        return moneyService.deposit(id, request.amount());
    }

    @PostMapping("/{id}/withdraw")
    public AccountResponse withdraw(@PathVariable Long id,
                                    @Valid @RequestBody AmountRequest request) {
        return moneyService.withdraw(id, request.amount());
    }
    @PostMapping("/transfer")
    public AccountResponse transfer(@Valid @RequestBody TransferRequest request) {
        return moneyService.transfer(request.fromAccountId(), request.toAccountId(), request.amount());
    }
}
