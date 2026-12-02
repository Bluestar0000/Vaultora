package com.banking.controller;

import com.banking.dto.StatementEntry;
import com.banking.security.AccountAccess;
import com.banking.service.StatementService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class StatementController {

    private final StatementService statementService;
    private final AccountAccess accountAccess;

    @GetMapping("/{id}/statement")
    public List<StatementEntry> statement(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        accountAccess.checkAccount(jwt, id);
        return statementService.getStatement(id, from, to, page, size);
    }
}