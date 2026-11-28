package com.banking.service;

import com.banking.dto.InterestRunResult;
import com.banking.entity.Account;
import com.banking.exception.BusinessException;
import com.banking.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class InterestJob {

    private static final ZoneId BANK_ZONE = ZoneId.of("Asia/Kolkata");

    private final AccountRepository accountRepository;
    private final InterestService interestService;

    public InterestRunResult run(YearMonth month) {
        if (!month.isBefore(YearMonth.now(BANK_ZONE))) {
            throw new BusinessException("Interest can only be paid for a completed month");
        }
        List<Long> ids = accountRepository.findIdsByTypeAndStatus(
                Account.Type.SAVINGS, Account.Status.ACTIVE);

        int paid = 0;
        for (Long id : ids) {
            try {
                if (interestService.postInterest(id, month)) {
                    paid++;
                }
            } catch (Exception e) {
                log.error("Interest failed for account {} for {}", id, month, e);
            }
        }
        log.info("Interest run for {}: checked {}, paid {}", month, ids.size(), paid);
        return new InterestRunResult(month.toString(), ids.size(), paid);
    }

    @Scheduled(cron = "0 0 1 1 * *", zone = "Asia/Kolkata")
    public void runMonthly() {
        run(YearMonth.now(BANK_ZONE).minusMonths(1));
    }
}