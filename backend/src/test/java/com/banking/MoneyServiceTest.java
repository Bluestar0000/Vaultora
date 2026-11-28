package com.banking;

import com.banking.dto.AccountResponse;
import com.banking.entity.Account;
import com.banking.entity.Transaction;
import com.banking.exception.BusinessException;
import com.banking.exception.NotFoundException;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import com.banking.service.MoneyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MoneyServiceTest {

    @Mock AccountRepository accountRepository;
    @Mock TransactionRepository transactionRepository;
    @InjectMocks MoneyService moneyService;

    @Test
    void withdrawReducesBalanceAndWritesDebitRow() {
        Account account = TestData.account(1L, "1000.00", Account.Status.ACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        AccountResponse response = moneyService.withdraw(1L, new BigDecimal("400.00"));

        assertThat(response.balance()).isEqualByComparingTo("600.00");
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(Transaction.Type.WITHDRAWAL);
        assertThat(captor.getValue().getDirection()).isEqualTo(Transaction.Direction.DEBIT);
    }

    @Test
    void withdrawFailsWhenFundsInsufficient() {
        Account account = TestData.account(1L, "100.00", Account.Status.ACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> moneyService.withdraw(1L, new BigDecimal("500.00")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Insufficient funds");

        assertThat(account.getBalance()).isEqualByComparingTo("100.00");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void withdrawFailsOnFrozenAccount() {
        Account account = TestData.account(1L, "1000.00", Account.Status.FROZEN);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> moneyService.withdraw(1L, new BigDecimal("10.00")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Account is not active");

        assertThat(account.getBalance()).isEqualByComparingTo("1000.00");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void depositFailsOnFrozenAccount() {
        Account account = TestData.account(1L, "1000.00", Account.Status.FROZEN);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> moneyService.deposit(1L, new BigDecimal("10.00")))
                .isInstanceOf(BusinessException.class);

        assertThat(account.getBalance()).isEqualByComparingTo("1000.00");
    }

    @Test
    void withdrawFailsWhenAccountMissing() {
        when(accountRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> moneyService.withdraw(99L, new BigDecimal("10.00")))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void zeroOrNegativeAmountsAreRejectedBeforeAnythingIsTouched() {
        assertThatThrownBy(() -> moneyService.withdraw(1L, new BigDecimal("-5.00")))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> moneyService.deposit(1L, BigDecimal.ZERO))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> moneyService.transfer(1L, 2L, new BigDecimal("-1.00")))
                .isInstanceOf(BusinessException.class);

        verifyNoInteractions(accountRepository, transactionRepository);
    }

    @Test
    void transferToSameAccountIsRejected() {
        assertThatThrownBy(() -> moneyService.transfer(1L, 1L, new BigDecimal("10.00")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Cannot transfer to the same account");

        verifyNoInteractions(accountRepository, transactionRepository);
    }

    @Test
    void transferToFrozenAccountIsRejectedAndNothingChanges() {
        Account from = TestData.account(1L, "1000.00", Account.Status.ACTIVE);
        Account to = TestData.account(2L, "200.00", Account.Status.FROZEN);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(to));

        assertThatThrownBy(() -> moneyService.transfer(1L, 2L, new BigDecimal("100.00")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Destination account is not active");

        assertThat(from.getBalance()).isEqualByComparingTo("1000.00");
        assertThat(to.getBalance()).isEqualByComparingTo("200.00");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transferMovesMoneyAndWritesTwoRowsWithTheSameReference() {
        Account from = TestData.account(1L, "1000.00", Account.Status.ACTIVE);
        Account to = TestData.account(2L, "200.00", Account.Status.ACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(to));

        moneyService.transfer(1L, 2L, new BigDecimal("300.00"));

        assertThat(from.getBalance()).isEqualByComparingTo("700.00");
        assertThat(to.getBalance()).isEqualByComparingTo("500.00");

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(captor.capture());
        List<Transaction> rows = captor.getAllValues();
        assertThat(rows.get(0).getReferenceNumber()).isEqualTo(rows.get(1).getReferenceNumber());
        assertThat(rows).extracting(Transaction::getDirection)
                .containsExactlyInAnyOrder(Transaction.Direction.DEBIT, Transaction.Direction.CREDIT);
    }
}