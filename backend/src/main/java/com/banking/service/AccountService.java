package com.banking.service;

import com.banking.dto.AccountResponse;
import com.banking.dto.OpenAccountRequest;
import com.banking.entity.Account;
import com.banking.entity.Customer;
import com.banking.entity.Transaction;
import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final BigDecimal SAVINGS_RATE = new BigDecimal("4.00");

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;

    @Transactional
    public AccountResponse open(OpenAccountRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Customer not found"));
        if (!"ACTIVE".equals(customer.getStatus())) {
            throw new BusinessException("Customer is not active");
        }

        Account account = new Account();
        account.setCustomer(customer);
        account.setAccountNumber(generateAccountNumber());
        account.setAccountType(request.accountType());
        account.setAnnualInterestRate(
                request.accountType() == Account.Type.SAVINGS ? SAVINGS_RATE : BigDecimal.ZERO);
        account.setBalance(request.initialDeposit());
        accountRepository.save(account);

        if (request.initialDeposit().signum() > 0) {
            Transaction deposit = new Transaction();
            deposit.setAccountId(account.getId());
            deposit.setType(Transaction.Type.DEPOSIT);
            deposit.setDirection(Transaction.Direction.CREDIT);
            deposit.setAmount(request.initialDeposit());
            deposit.setDescription("Initial deposit");
            transactionRepository.save(deposit);
        }

        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        return toResponse(account);
    }

    private String generateAccountNumber() {
        String number;
        do {
            number = "VLT" + ThreadLocalRandom.current().nextLong(1_000_000_000L, 10_000_000_000L);
        } while (accountRepository.existsByAccountNumber(number));
        return number;
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(),
                account.getAccountType(), account.getBalance(), account.getStatus(),
                account.getCustomer().getId());
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listForCustomer(Long customerId) {
        return accountRepository.findByCustomer_IdOrderByIdAsc(customerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Long idByAccountNumber(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber.trim())
                .map(Account::getId)
                .orElseThrow(() -> new NotFoundException("Recipient account not found"));
    }
}