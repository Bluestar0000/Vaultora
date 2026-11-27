package com.banking.dto;

import com.banking.entity.Account;

import java.math.BigDecimal;

public record AccountResponse(Long id, String accountNumber, Account.Type accountType,
                              BigDecimal balance, Account.Status status, Long customerId) {
}
