import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Account, AccountType, ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/errors';

@Component({
  selector: 'app-dashboard',
  imports: [ReactiveFormsModule, RouterLink, CurrencyPipe],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);

  protected readonly accounts = signal<Account[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly message = signal('');
  protected readonly formError = signal('');
  protected readonly busy = signal(false);

  // Sum in whole paise so the total never shows rounding noise (display only)
  protected readonly total = computed(
    () => this.accounts().reduce((sum, a) => sum + Math.round(a.balance * 100), 0) / 100,
  );

  protected readonly form = this.fb.nonNullable.group({
    accountType: ['SAVINGS' as AccountType],
    initialDeposit: ['0', [Validators.required, Validators.pattern(/^\d{1,15}(\.\d{1,2})?$/)]],
  });

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    this.api.myAccounts().subscribe({
      next: (list) => {
        this.accounts.set(list);
        this.loading.set(false);
      },
      error: (e: unknown) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected open(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const customerId = this.auth.customerId();
    if (customerId === null) {
      this.formError.set('Only customers can open accounts.');
      return;
    }
    this.busy.set(true);
    this.formError.set('');
    this.message.set('');
    const v = this.form.getRawValue();

    this.api.openAccount(customerId, v.accountType, Number(v.initialDeposit)).subscribe({
      next: (a) => {
        this.message.set(`Account ${a.accountNumber} opened.`);
        this.form.reset({ accountType: 'SAVINGS', initialDeposit: '0' });
        this.busy.set(false);
        this.load();
      },
      error: (e: unknown) => {
        this.formError.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}