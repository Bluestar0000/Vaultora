package com.banking.service;

import com.banking.dto.*;
import com.banking.entity.AppUser;
import com.banking.exception.BusinessException;
import com.banking.exception.UnauthorizedException;
import com.banking.repository.AppUserRepository;
import com.banking.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final CustomerService customerService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (appUserRepository.existsByEmail(email)) {
            throw new BusinessException("Email is already registered");
        }
        CustomerResponse customer = customerService.create(new CreateCustomerRequest(
                request.fullName(), email, request.phone(), request.address()));

        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(AppUser.Role.CUSTOMER);
        user.setCustomerId(customer.id());
        appUserRepository.save(user);
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        AppUser user = appUserRepository.findByEmail(request.email().trim().toLowerCase())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        return toResponse(user);
    }

    private AuthResponse toResponse(AppUser user) {
        return new AuthResponse(jwtService.issue(user), user.getRole().name(),
                user.getCustomerId(), jwtService.ttlSeconds());
    }
}