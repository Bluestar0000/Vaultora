package com.banking.service;

import com.banking.entity.Account;
import com.banking.entity.Transaction;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;

@Service
@RequiredArgsConstructor
public class InterestService {

    private static final BigDecimal MONTHS_TIMES_PERCENT = new BigDecimal("1200");

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final JdbcTemplate jdbc;

    /** Returns true if interest was paid, false if skipped (already paid, not eligible, or zero). */
    @Transactional
    public boolean postInterest(Long accountId, YearMonth month) {
        Account account = accountRepository.findByIdForUpdate(accountId).orElse(null);
        if (account == null
                || account.getStatus() != Account.Status.ACTIVE
                || account.getAccountType() != Account.Type.SAVINGS) {
            return false;
        }

        BigDecimal interest = account.getBalance()
                .multiply(account.getAnnualInterestRate())
                .divide(MONTHS_TIMES_PERCENT, 2, RoundingMode.HALF_UP);
        if (interest.signum() <= 0) {
            return false;
        }

        // Claim the month first. The primary key (account_id, period_month) makes this
        // succeed only once; a second attempt inserts 0 rows and we stop.
        int claimed = jdbc.update(
                "INSERT INTO interest_postings (account_id, period_month, amount) "
                        + "VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                accountId, month.atDay(1), interest);
        if (claimed == 0) {
            return false;
        }

        account.setBalance(account.getBalance().add(interest));

        Transaction tx = new Transaction();
        tx.setAccountId(accountId);
        tx.setType(Transaction.Type.INTEREST);
        tx.setDirection(Transaction.Direction.CREDIT);
        tx.setAmount(interest);
        tx.setDescription("Interest for " + month);
        transactionRepository.save(tx);
        return true;
    }
}