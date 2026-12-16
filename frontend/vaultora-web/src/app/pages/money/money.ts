import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Account, ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/errors';

type Mode = 'deposit' | 'withdraw' | 'transfer';

function positive(control: AbstractControl): ValidationErrors | null {
  return Number(control.value) > 0 ? null : { positive: true };
}

@Component({
  selector: 'app-money',
  imports: [ReactiveFormsModule],
  templateUrl: './money.html',
  styleUrl: './money.scss',
})
export class Money implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);

  protected readonly accounts = signal<Account[]>([]);
  protected readonly activeAccounts = computed(() => this.accounts().filter((a) => a.status === 'ACTIVE'));
  protected readonly mode = signal<Mode>('deposit');
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly success = signal('');

  private attemptKey = crypto.randomUUID();

  protected readonly form = this.fb.nonNullable.group({
    accountId: [0, [Validators.min(1)]],
    toAccountNumber: [''],
    amount: ['', [Validators.required, Validators.pattern(/^\d{1,15}(\.\d{1,2})?$/), positive]],
  });

  ngOnInit(): void {
    this.form.valueChanges.subscribe(() => (this.attemptKey = crypto.randomUUID()));
    this.loadAccounts(Number(this.route.snapshot.queryParamMap.get('account')) || 0);
  }

  private loadAccounts(preferredId: number): void {
    this.api.myAccounts().subscribe({
      next: (list) => {
        this.accounts.set(list);
        const active = list.filter((a) => a.status === 'ACTIVE');
        const chosen = active.find((a) => a.id === preferredId) ?? active[0];
        if (chosen) {
          this.form.controls.accountId.setValue(chosen.id);
        }
      },
      error: (e: unknown) => this.error.set(errorMessage(e)),
    });
  }

  protected setMode(mode: Mode): void {
    this.mode.set(mode);
    this.attemptKey = crypto.randomUUID();
    this.error.set('');
    this.success.set('');
    this.form.controls.toAccountNumber.setValidators(mode === 'transfer' ? [Validators.required] : []);
    this.form.controls.toAccountNumber.updateValueAndValidity();
  }

  protected submit(): void {
    if (this.busy()) {
      return;
    }
    this.error.set('');
    this.success.set('');
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const amount = Number(v.amount);
    const from = this.accounts().find((a) => a.id === v.accountId);
    const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });

    const question =
      this.mode() === 'transfer'
        ? `Send ${money.format(amount)} from ${from?.accountNumber} to ${v.toAccountNumber.trim()}?`
        : `${this.mode() === 'deposit' ? 'Deposit' : 'Withdraw'} ${money.format(amount)} ${
            this.mode() === 'deposit' ? 'into' : 'from'
          } ${from?.accountNumber}?`;
    if (!confirm(question)) {
      return;
    }

    const key = this.attemptKey;
    const call =
      this.mode() === 'deposit'
        ? this.api.deposit(v.accountId, amount, key)
        : this.mode() === 'withdraw'
          ? this.api.withdraw(v.accountId, amount, key)
          : this.api.transfer(v.accountId, v.toAccountNumber.trim(), amount, key);

    this.busy.set(true);
    call.subscribe({
      next: (updated) => {
        this.success.set(`Done. New balance of ${updated.accountNumber}: ${money.format(updated.balance)}`);
        this.form.patchValue({ amount: '', toAccountNumber: '' });
        this.form.markAsUntouched();
        this.busy.set(false);
        this.loadAccounts(v.accountId);
      },
      error: (e: unknown) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}