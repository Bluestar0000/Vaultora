package com.banking;

import com.banking.entity.Account;
import com.banking.entity.Customer;

import java.math.BigDecimal;

final class TestData {

    private TestData() {}

    static Account account(Long id, String balance, Account.Status status) {
        Customer customer = new Customer();
        customer.setId(1L);

        Account account = new Account();
        account.setId(id);
        account.setCustomer(customer);
        account.setAccountNumber("ACC" + id);
        account.setAccountType(Account.Type.SAVINGS);
        account.setBalance(new BigDecimal(balance));
        account.setStatus(status);
        return account;
    }
}