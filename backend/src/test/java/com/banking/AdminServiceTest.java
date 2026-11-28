package com.banking;

import com.banking.entity.Account;
import com.banking.exception.BusinessException;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.service.AdminService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock CustomerRepository customerRepository;
    @Mock AccountRepository accountRepository;
    @InjectMocks AdminService adminService;

    @Test
    void closeIsRejectedWhileBalanceIsNotZero() {
        Account account = TestData.account(1L, "50.00", Account.Status.ACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> adminService.close(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("zero");

        assertThat(account.getStatus()).isEqualTo(Account.Status.ACTIVE);
    }

    @Test
    void closeSucceedsWhenBalanceIsZero() {
        Account account = TestData.account(1L, "0.00", Account.Status.ACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        adminService.close(1L);

        assertThat(account.getStatus()).isEqualTo(Account.Status.CLOSED);
    }

    @Test
    void closedAccountCannotBeFrozen() {
        Account account = TestData.account(1L, "0.00", Account.Status.CLOSED);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> adminService.freeze(1L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void freezeMakesAccountFrozen() {
        Account account = TestData.account(1L, "100.00", Account.Status.ACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        adminService.freeze(1L);

        assertThat(account.getStatus()).isEqualTo(Account.Status.FROZEN);
    }
}