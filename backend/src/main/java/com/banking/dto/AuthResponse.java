package com.banking.dto;

public record AuthResponse(String token, String role, Long customerId, long expiresInSeconds) {
}