package com.banking;

import com.banking.entity.Account;
import com.banking.entity.Customer;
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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ConcurrentTransferTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @Autowired MoneyService moneyService;
    @Autowired CustomerRepository customerRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Long customerId;
    private Long accountA;
    private Long accountB;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        Customer customer = new Customer();
        customer.setFullName("Transfer Test");
        customer.setEmail(suffix + "@test.com");
        customer.setPhone("T" + suffix);
        customerRepository.save(customer);
        customerId = customer.getId();

        accountA = createAccount(customer, "TA" + suffix);
        accountB = createAccount(customer, "TB" + suffix);
    }

    private Long createAccount(Customer customer, String number) {
        Account account = new Account();
        account.setCustomer(customer);
        account.setAccountNumber(number);
        account.setAccountType(Account.Type.CURRENT);
        account.setBalance(new BigDecimal("10000.00"));
        accountRepository.save(account);
        return account.getId();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM transactions WHERE account_id IN (?, ?)", accountA, accountB);
        jdbc.update("DELETE FROM accounts WHERE account_id IN (?, ?)", accountA, accountB);
        jdbc.update("DELETE FROM customers WHERE customer_id = ?", customerId);
    }

    @Test
    void oppositeTransfersDoNotDeadlockAndKeepTotalMoney() throws Exception {
        int perDirection = 20;
        BigDecimal amount = new BigDecimal("10.00");
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Void>> futures = new ArrayList<>();

        for (int i = 0; i < perDirection; i++) {
            futures.add(pool.submit(() -> {
                go.await();
                moneyService.transfer(accountA, accountB, amount);
                return null;
            }));
            futures.add(pool.submit(() -> {
                go.await();
                moneyService.transfer(accountB, accountA, amount);
                return null;
            }));
        }

        go.countDown();            // release all threads together
        int failures = 0;
        for (Future<Void> f : futures) {
            try {
                f.get();
            } catch (ExecutionException e) {
                failures++;
                System.out.println("Transfer failed: " + e.getCause());
            }
        }
        pool.shutdown();

        BigDecimal total = jdbc.queryForObject(
                "SELECT SUM(balance) FROM accounts WHERE account_id IN (?, ?)",
                BigDecimal.class, accountA, accountB);
        Long ledgerRows = jdbc.queryForObject(
                "SELECT COUNT(*) FROM transactions WHERE account_id IN (?, ?)",
                Long.class, accountA, accountB);

        assertThat(failures).isZero();
        assertThat(total).isEqualByComparingTo("20000.00");
        assertThat(ledgerRows).isEqualTo(80L);
    }
}