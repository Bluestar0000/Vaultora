package com.banking;

import com.banking.entity.Account;
import com.banking.entity.Customer;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.service.InterestService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.TimeZone;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class InterestServiceIntegrationTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @Autowired InterestService interestService;
    @Autowired CustomerRepository customerRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Long customerId;
    private Long accountId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        Customer customer = new Customer();
        customer.setFullName("Interest Test");
        customer.setEmail(suffix + "@test.com");
        customer.setPhone("I" + suffix);
        customerRepository.save(customer);
        customerId = customer.getId();

        Account account = new Account();
        account.setCustomer(customer);
        account.setAccountNumber("INT" + suffix);
        account.setAccountType(Account.Type.SAVINGS);
        account.setBalance(new BigDecimal("10000.00"));
        account.setAnnualInterestRate(new BigDecimal("4.00"));
        accountRepository.save(account);
        accountId = account.getId();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM interest_postings WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM transactions WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM accounts WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM customers WHERE customer_id = ?", customerId);
    }

    @Test
    void interestIsPaidOnlyOncePerMonth() {
        YearMonth month = YearMonth.of(2026, 10);

        boolean first = interestService.postInterest(accountId, month);
        boolean second = interestService.postInterest(accountId, month);

        assertThat(first).isTrue();
        assertThat(second).isFalse();

        BigDecimal balance = accountRepository.findById(accountId).orElseThrow().getBalance();
        assertThat(balance).isEqualByComparingTo("10033.33");   // 10000 x 4% / 12, paid once

        Long postings = jdbc.queryForObject(
                "SELECT COUNT(*) FROM interest_postings WHERE account_id = ?", Long.class, accountId);
        Long ledgerRows = jdbc.queryForObject(
                "SELECT COUNT(*) FROM transactions WHERE account_id = ? AND transaction_type = 'INTEREST'",
                Long.class, accountId);
        assertThat(postings).isEqualTo(1L);
        assertThat(ledgerRows).isEqualTo(1L);
    }

    @Test
    void frozenAccountEarnsNoInterest() {
        Account account = accountRepository.findById(accountId).orElseThrow();
        account.setStatus(Account.Status.FROZEN);
        accountRepository.save(account);

        boolean paid = interestService.postInterest(accountId, YearMonth.of(2026, 10));

        assertThat(paid).isFalse();
        assertThat(accountRepository.findById(accountId).orElseThrow().getBalance())
                .isEqualByComparingTo("10000.00");
    }
}