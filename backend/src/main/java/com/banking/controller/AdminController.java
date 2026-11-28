package com.banking.controller;

import com.banking.dto.*;
import com.banking.entity.Account;
import com.banking.service.AdminService;
import com.banking.service.InterestJob;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final InterestJob interestJob;

    @GetMapping("/summary")
    public AdminSummary summary() {
        return adminService.summary();
    }

    @GetMapping("/customers")
    public PageResponse<CustomerResponse> customers(@RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return adminService.listCustomers(page, size);
    }

    @GetMapping("/accounts")
    public PageResponse<AccountResponse> accounts(@RequestParam(required = false) Account.Status status,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return adminService.listAccounts(status, page, size);
    }

    @PostMapping("/accounts/{id}/freeze")
    public AccountResponse freeze(@PathVariable Long id) {
        return adminService.freeze(id);
    }

    @PostMapping("/accounts/{id}/unfreeze")
    public AccountResponse unfreeze(@PathVariable Long id) {
        return adminService.unfreeze(id);
    }

    @PostMapping("/accounts/{id}/close")
    public AccountResponse close(@PathVariable Long id) {
        return adminService.close(id);
    }

    @PostMapping("/interest/run")
    public InterestRunResult runInterest(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return interestJob.run(month);
    }
}