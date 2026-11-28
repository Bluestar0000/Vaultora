package com.banking.service;
import java.util.UUID;
import com.banking.dto.AccountResponse;
import com.banking.entity.Account;
import com.banking.entity.Transaction;
import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class MoneyService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    @Transactional
    public AccountResponse deposit(Long accountId, BigDecimal amount) {
        requirePositive(amount);
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new NotFoundException("Account not found"));

        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new BusinessException("Account is not active");
        }

        account.setBalance(account.getBalance().add(amount));
        accountRepository.save(account);

        recordTransaction(account.getId(), Transaction.Type.DEPOSIT,
                Transaction.Direction.CREDIT, amount, "Deposit");

        return toResponse(account);
    }

    @Transactional
    public AccountResponse withdraw(Long accountId, BigDecimal amount) {
        requirePositive(amount);
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new NotFoundException("Account not found"));

        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new BusinessException("Account is not active");
        }
        if (account.getBalance().compareTo(amount) < 0) {
            throw new BusinessException("Insufficient funds");
        }

        account.setBalance(account.getBalance().subtract(amount));
        accountRepository.save(account);

        recordTransaction(account.getId(), Transaction.Type.WITHDRAWAL,
                Transaction.Direction.DEBIT, amount, "Withdrawal");

        return toResponse(account);
    }

    @Transactional
    public AccountResponse transfer(Long fromId, Long toId, BigDecimal amount) {
        requirePositive(amount);
        if (fromId.equals(toId)) {
            throw new BusinessException("Cannot transfer to the same account");
        }

        Long firstId = Math.min(fromId, toId);
        Long secondId = Math.max(fromId, toId);
        Account first = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new NotFoundException("Account not found: " + firstId));
        Account second = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new NotFoundException("Account not found: " + secondId));

        Account from = fromId.equals(firstId) ? first : second;
        Account to = toId.equals(firstId) ? first : second;

        if (from.getStatus() != Account.Status.ACTIVE) {
            throw new BusinessException("Source account is not active");
        }
        if (to.getStatus() != Account.Status.ACTIVE) {
            throw new BusinessException("Destination account is not active");
        }
        if (from.getBalance().compareTo(amount) < 0) {
            throw new BusinessException("Insufficient funds");
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        accountRepository.save(from);
        accountRepository.save(to);

        UUID reference = UUID.randomUUID();
        recordTransfer(from.getId(), to.getId(), Transaction.Direction.DEBIT, amount, reference);
        recordTransfer(to.getId(), from.getId(), Transaction.Direction.CREDIT, amount, reference);

        return toResponse(from);
    }

    private void recordTransfer(Long accountId, Long otherAccountId,
                                Transaction.Direction direction,
                                BigDecimal amount, UUID reference) {
        Transaction tx = new Transaction();
        tx.setReferenceNumber(reference);
        tx.setAccountId(accountId);
        tx.setRelatedAccountId(otherAccountId);
        tx.setType(Transaction.Type.TRANSFER);
        tx.setDirection(direction);
        tx.setAmount(amount);
        tx.setDescription("Transfer");
        transactionRepository.save(tx);
    }

    private void recordTransaction(Long accountId, Transaction.Type type,
                                   Transaction.Direction direction,
                                   BigDecimal amount, String description) {
        Transaction tx = new Transaction();
        tx.setAccountId(accountId);
        tx.setType(type);
        tx.setDirection(direction);
        tx.setAmount(amount);
        tx.setDescription(description);
        transactionRepository.save(tx);
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(),
                account.getAccountType(), account.getBalance(), account.getStatus(),
                account.getCustomer().getId());
    }
    private void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessException("Amount must be greater than zero");
        }
    }
}
