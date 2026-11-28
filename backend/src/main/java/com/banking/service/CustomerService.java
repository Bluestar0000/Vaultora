package com.banking.service;

import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerResponse;
import com.banking.entity.Customer;
import com.banking.exception.BusinessException;
import com.banking.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;

    @Transactional
    public CustomerResponse create(CreateCustomerRequest request) {
        if (customerRepository.existsByEmail(request.email())) {
            throw new BusinessException("Email is already registered");
        }
        if (customerRepository.existsByPhone(request.phone())) {
            throw new BusinessException("Phone number is already registered");
        }

        Customer customer = new Customer();
        customer.setFullName(request.fullName());
        customer.setEmail(request.email());
        customer.setPhone(request.phone());
        customer.setAddress(request.address());
        customerRepository.save(customer);

        return new CustomerResponse(customer.getId(), customer.getFullName(),
                customer.getEmail(), customer.getPhone(), customer.getAddress(),
                customer.getStatus());
    }
}
