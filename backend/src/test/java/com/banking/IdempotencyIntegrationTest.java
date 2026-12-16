package com.banking;

import com.banking.dto.AccountResponse;
import com.banking.entity.Account;
import com.banking.entity.Customer;
import com.banking.exception.BusinessException;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.service.IdempotencyService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class IdempotencyIntegrationTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @Autowired IdempotencyService idempotency;
    @Autowired MoneyService moneyService;
    @Autowired CustomerRepository customerRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired JdbcTemplate jdbc;

    private Long customerId;
    private Long accountId;
    private String owner;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        owner = "owner-" + suffix;

        Customer customer = new Customer();
        customer.setFullName("Idempotency Test");
        customer.setEmail(suffix + "@test.com");
        customer.setPhone("D" + suffix);
        customerRepository.save(customer);
        customerId = customer.getId();

        Account account = new Account();
        account.setCustomer(customer);
        account.setAccountNumber("IDM" + suffix);
        account.setAccountType(Account.Type.CURRENT);
        account.setBalance(new BigDecimal("10000.00"));
        accountRepository.save(account);
        accountId = account.getId();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM idempotency_keys WHERE owner = ?", owner);
        jdbc.update("DELETE FROM transactions WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM accounts WHERE account_id = ?", accountId);
        jdbc.update("DELETE FROM customers WHERE customer_id = ?", customerId);
    }

    private AccountResponse withdraw(String key, String amount) {
        BigDecimal value = new BigDecimal(amount);
        return idempotency.run(owner, key, IdempotencyService.hash("withdraw", accountId, value),
                () -> moneyService.withdraw(accountId, value));
    }

    private long withdrawalRows() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM transactions WHERE account_id = ? AND transaction_type = 'WITHDRAWAL'",
                Long.class, accountId);
    }

    private BigDecimal balance() {
        return accountRepository.findById(accountId).orElseThrow().getBalance();
    }

    @Test
    void sameKeyTwiceMovesMoneyOnce() {
        AccountResponse first = withdraw("key-0000001", "100.00");
        AccountResponse second = withdraw("key-0000001", "100.00");

        assertThat(second.balance()).isEqualByComparingTo(first.balance());
        assertThat(balance()).isEqualByComparingTo("9900.00");
        assertThat(withdrawalRows()).isEqualTo(1L);
    }

    @Test
    void differentKeysAreIndependentPayments() {
        withdraw("key-0000002", "100.00");
        withdraw("key-0000003", "100.00");

        assertThat(balance()).isEqualByComparingTo("9800.00");
        assertThat(withdrawalRows()).isEqualTo(2L);
    }

    @Test
    void sameKeyWithDifferentAmountIsRejected() {
        withdraw("key-0000004", "100.00");

        assertThatThrownBy(() -> withdraw("key-0000004", "200.00"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("different request");

        assertThat(balance()).isEqualByComparingTo("9900.00");
        assertThat(withdrawalRows()).isEqualTo(1L);
    }

    @Test
    void failedRequestLeavesNoKeyBehindSoARetryCanRun() {
        assertThatThrownBy(() -> withdraw("key-0000005", "50000.00"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Insufficient funds");

        Long keys = jdbc.queryForObject(
                "SELECT COUNT(*) FROM idempotency_keys WHERE owner = ?", Long.class, owner);
        assertThat(keys).isZero();
    }

    @Test
    void simultaneousDuplicateRequestsMoveMoneyOnce() throws Exception {
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<AccountResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                go.await();
                return withdraw("key-concurrent", "100.00");
            }));
        }
        go.countDown();
        for (Future<AccountResponse> future : futures) {
            assertThat(future.get().balance()).isEqualByComparingTo("9900.00");
        }
        pool.shutdown();

        assertThat(balance()).isEqualByComparingTo("9900.00");
        assertThat(withdrawalRows()).isEqualTo(1L);
    }
}