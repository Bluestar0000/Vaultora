package com.banking.dto;

public record AdminSummary(long customers, long accounts, long activeAccounts,
                           long frozenAccounts, long closedAccounts) {
}