package com.banking.service;

import com.banking.dto.StatementEntry;
import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StatementService {

    private static final ZoneId BANK_ZONE = ZoneId.of("Asia/Kolkata");

    // The window function runs over ALL rows of the account first and
    // then the date filter is applied so the running balance stays correct.
    private static final String SQL = """
            SELECT * FROM (
                SELECT transaction_id, reference_number, created_at, transaction_type,
                       direction, amount, description,
                       SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END)
                           OVER (PARTITION BY account_id ORDER BY created_at, transaction_id)
                           AS running_balance
                FROM transactions
                WHERE account_id = ? AND status = 'SUCCESS'
            ) t
            WHERE created_at >= ? AND created_at < ?
            ORDER BY created_at DESC, transaction_id DESC
            LIMIT ? OFFSET ?
            """;

    private final JdbcTemplate jdbc;
    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public List<StatementEntry> getStatement(Long accountId, LocalDate from, LocalDate to,
                                             int page, int size) {
        if (!accountRepository.existsById(accountId)) {
            throw new NotFoundException("Account not found");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException("page must be >= 0 and size between 1 and 100");
        }
        LocalDate start = from != null ? from : LocalDate.of(1970, 1, 1);
        LocalDate end = to != null ? to : LocalDate.of(2100, 1, 1);
        if (end.isBefore(start)) {
            throw new BusinessException("'to' date cannot be before 'from' date");
        }

        OffsetDateTime fromTs = start.atStartOfDay(BANK_ZONE).toOffsetDateTime();
        OffsetDateTime toTs = end.plusDays(1).atStartOfDay(BANK_ZONE).toOffsetDateTime();

        return jdbc.query(SQL, (rs, rowNum) -> new StatementEntry(
                        rs.getLong("transaction_id"),
                        rs.getObject("reference_number", UUID.class),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                        rs.getString("transaction_type"),
                        rs.getString("direction"),
                        rs.getBigDecimal("amount"),
                        rs.getString("description"),
                        rs.getBigDecimal("running_balance")),
                accountId, fromTs, toTs, size, page * size);
    }
}