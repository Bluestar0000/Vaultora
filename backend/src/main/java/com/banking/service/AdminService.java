package com.banking.service;

import com.banking.dto.*;
import com.banking.entity.Account;
import com.banking.entity.Customer;
import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public AdminSummary summary() {
        return new AdminSummary(
                customerRepository.count(),
                accountRepository.count(),
                accountRepository.countByStatus(Account.Status.ACTIVE),
                accountRepository.countByStatus(Account.Status.FROZEN),
                accountRepository.countByStatus(Account.Status.CLOSED));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> listCustomers(int page, int size) {
        Page<Customer> result = customerRepository.findAll(pageRequest(page, size));
        return PageResponse.from(result.map(c -> new CustomerResponse(c.getId(), c.getFullName(),
                c.getEmail(), c.getPhone(), c.getAddress(), c.getStatus())));
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> listAccounts(Account.Status status, int page, int size) {
        Pageable pageable = pageRequest(page, size);
        Page<Account> result = status == null
                ? accountRepository.findAll(pageable)
                : accountRepository.findByStatus(status, pageable);
        return PageResponse.from(result.map(this::toResponse));
    }

    @Transactional
    public AccountResponse freeze(Long accountId) {
        Account account = lock(accountId);
        if (account.getStatus() == Account.Status.CLOSED) {
            throw new BusinessException("A closed account cannot be frozen");
        }
        if (account.getStatus() == Account.Status.FROZEN) {
            throw new BusinessException("Account is already frozen");
        }
        account.setStatus(Account.Status.FROZEN);
        return toResponse(account);
    }

    @Transactional
    public AccountResponse unfreeze(Long accountId) {
        Account account = lock(accountId);
        if (account.getStatus() != Account.Status.FROZEN) {
            throw new BusinessException("Only a frozen account can be unfrozen");
        }
        account.setStatus(Account.Status.ACTIVE);
        return toResponse(account);
    }

    @Transactional
    public AccountResponse close(Long accountId) {
        Account account = lock(accountId);
        if (account.getStatus() == Account.Status.CLOSED) {
            throw new BusinessException("Account is already closed");
        }
        if (account.getBalance().signum() != 0) {
            throw new BusinessException(
                    "Balance must be zero before closing; withdraw or transfer the funds first");
        }
        account.setStatus(Account.Status.CLOSED);
        return toResponse(account);
    }

    private Account lock(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new NotFoundException("Account not found"));
    }

    private Pageable pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException("page must be >= 0 and size between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by("id"));
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(),
                account.getAccountType(), account.getBalance(), account.getStatus(),
                account.getCustomer().getId());
    }
}