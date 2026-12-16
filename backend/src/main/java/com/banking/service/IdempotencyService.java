package com.banking.service;

import com.banking.dto.AccountResponse;
import com.banking.entity.Account;
import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_-]{8,64}$");

    private final JdbcTemplate jdbc;
    private final AccountRepository accountRepository;

    @Transactional
    public AccountResponse run(
            String owner,
            String key,
            String requestHash,
            Supplier<AccountResponse> action) {

        if (key == null || key.isBlank()) {
            return action.get();
        }

        if (!KEY.matcher(key).matches()) {
            throw new BusinessException(
                    "Idempotency-Key must be 8 to 64 letters, digits, '-' or '_'");
        }

        int claimed = jdbc.update(
                "INSERT INTO idempotency_keys (owner, idem_key, request_hash) VALUES (?, ?, ?) "
                        + "ON CONFLICT DO NOTHING",
                owner,
                key,
                requestHash);

        if (claimed == 0) {
            return replay(owner, key, requestHash);
        }

        AccountResponse response = action.get();

        jdbc.update(
                "UPDATE idempotency_keys SET resp_account_id = ?, resp_balance = ? "
                        + "WHERE owner = ? AND idem_key = ?",
                response.id(),
                response.balance(),
                owner,
                key);

        return response;
    }

    private AccountResponse replay(String owner, String key, String requestHash) {

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT request_hash, resp_account_id, resp_balance "
                        + "FROM idempotency_keys "
                        + "WHERE owner = ? AND idem_key = ?",
                owner,
                key);

        if (!requestHash.equals(row.get("request_hash"))) {
            throw new BusinessException(
                    "This Idempotency-Key was already used for a different request");
        }

        Object accountId = row.get("resp_account_id");

        if (accountId == null) {
            throw new BusinessException(
                    "A request with this key is still being processed");
        }

        Account account = accountRepository.findById(((Number) accountId).longValue())
                .orElseThrow(() -> new NotFoundException("Account not found"));

        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getAccountType(),
                (BigDecimal) row.get("resp_balance"),
                account.getStatus(),
                account.getCustomer().getId());
    }

    public static String hash(Object... parts) {

        StringBuilder text = new StringBuilder();

        for (Object part : parts) {
            if (part instanceof BigDecimal amount) {
                text.append(
                        amount.setScale(2, RoundingMode.HALF_UP).toPlainString());
            } else {
                text.append(part);
            }
            text.append('|');
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(text.toString().getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Scheduled(fixedRate = 3_600_000, initialDelay = 60_000)
    @Transactional
    public void purgeOldKeys() {

        int removed = jdbc.update(
                "DELETE FROM idempotency_keys "
                        + "WHERE created_at < NOW() - INTERVAL '24 hours'");

        if (removed > 0) {
            log.info("Removed {} expired idempotency keys", removed);
        }
    }
}