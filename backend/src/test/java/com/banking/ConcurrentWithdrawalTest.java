package com.banking;

import com.banking.entity.Account;
import com.banking.entity.Customer;
import com.banking.exception.BusinessException;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.service.MoneyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ConcurrentWithdrawalTest {

    // Same time zone fix as the app's VM option, so tests can connect to PostgreSQL
    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @Autowired MoneyService moneyService;
    @Autowired CustomerRepository customerRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Long customerId;
    private Long accountId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        Customer customer = new Customer();
        customer.setFullName("Test User");
        customer.setEmail(suffix + "@test.com");
        customer.setPhone("T" + suffix);
        customerRepository.save(customer);
        customerId = customer.getId();

        Account account = new Account();
        account.setCustomer(customer);
        account.setAccountNumber("TST" + suffix);
        account.setAccountType(Account.Type.SAVINGS);
        account.setBalance(new BigDecimal("10000.00"));
        accountRepository.save(account);
        accountId = account.getId();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM transactions WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM accounts WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM customers WHERE customer_id = ?", customerId);
    }

    @Test
    void simultaneousWithdrawalsOnlyOneSucceeds() throws Exception {
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        List<Future<Void>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();                       // all threads wait here, then start together
                try {
                    moneyService.withdraw(accountId, new BigDecimal("8000.00"));
                    successes.incrementAndGet();
                } catch (BusinessException ignored) {
                    // "Insufficient funds" is the correct result for the losers
                }
                return null;
            }));
        }

        ready.await();
        go.countDown();
        for (Future<Void> f : futures) {
            f.get();
        }
        pool.shutdown();

        Long withdrawalRows = jdbc.queryForObject(
                "SELECT COUNT(*) FROM transactions WHERE account_id = ? AND transaction_type = 'WITHDRAWAL'",
                Long.class, accountId);
        BigDecimal balance = accountRepository.findById(accountId).orElseThrow().getBalance();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(withdrawalRows).isEqualTo(1L);
        assertThat(balance).isEqualByComparingTo("2000.00");
    }
}
