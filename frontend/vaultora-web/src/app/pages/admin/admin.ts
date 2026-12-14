import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Account, AccountStatus } from '../../core/api.service';
import {
  AccountAction,
  AdminService,
  AdminSummary,
  Customer,
  InterestRunResult,
  PageResponse,
} from '../../core/admin.service';
import { errorMessage } from '../../core/errors';

type Tab = 'accounts' | 'customers';

@Component({
  selector: 'app-admin',
  imports: [CurrencyPipe],
  templateUrl: './admin.html',
  styleUrl: './admin.scss',
})
export class Admin implements OnInit {
  private readonly admin = inject(AdminService);

  protected readonly size = 10;
  protected readonly summary = signal<AdminSummary | null>(null);
  protected readonly tab = signal<Tab>('accounts');
  protected readonly statusFilter = signal<AccountStatus | ''>('');
  protected readonly page = signal(0);
  protected readonly accounts = signal<PageResponse<Account> | null>(null);
  protected readonly customers = signal<PageResponse<Customer> | null>(null);
  protected readonly current = computed(() =>
    this.tab() === 'accounts' ? this.accounts() : this.customers(),
  );

  protected readonly error = signal('');
  protected readonly message = signal('');
  protected readonly busy = signal(false);

  protected readonly interestMonth = signal(this.previousMonth());
  protected readonly interestResult = signal<InterestRunResult | null>(null);

  ngOnInit(): void {
    this.loadSummary();
    this.loadList();
  }

  protected setTab(tab: Tab): void {
    this.tab.set(tab);
    this.page.set(0);
    this.loadList();
  }

  protected setFilter(value: string): void {
    this.statusFilter.set(value as AccountStatus | '');
    this.page.set(0);
    this.loadList();
  }

  protected go(delta: number): void {
    this.page.update((p) => Math.max(0, p + delta));
    this.loadList();
  }

  protected act(action: AccountAction, account: Account): void {
    if (!confirm(`${action.toUpperCase()} account ${account.accountNumber}?`)) {
      return;
    }
    const past = { freeze: 'frozen', unfreeze: 'unfrozen', close: 'closed' }[action];
    this.busy.set(true);
    this.error.set('');
    this.message.set('');

    this.admin.changeStatus(action, account.id).subscribe({
      next: () => {
        this.message.set(`Account ${account.accountNumber} ${past}.`);
        this.busy.set(false);
        this.loadList();
        this.loadSummary();
      },
      error: (e: unknown) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  protected runInterest(): void {
    const month = this.interestMonth();
    if (!month) {
      return;
    }
    if (!confirm(`Pay savings interest for ${month}? Running it twice for the same month pays nothing extra.`)) {
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.message.set('');
    this.interestResult.set(null);

    this.admin.runInterest(month).subscribe({
      next: (r) => {
        this.interestResult.set(r);
        this.busy.set(false);
        this.loadList();
      },
      error: (e: unknown) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  private loadSummary(): void {
    this.admin.summary().subscribe({
      next: (s) => this.summary.set(s),
      error: (e: unknown) => this.error.set(errorMessage(e)),
    });
  }

  private loadList(): void {
    if (this.tab() === 'accounts') {
      this.admin.accounts(this.statusFilter(), this.page(), this.size).subscribe({
        next: (r) => this.accounts.set(r),
        error: (e: unknown) => this.error.set(errorMessage(e)),
      });
    } else {
      this.admin.customers(this.page(), this.size).subscribe({
        next: (r) => this.customers.set(r),
        error: (e: unknown) => this.error.set(errorMessage(e)),
      });
    }
  }

  // The latest COMPLETED month, e.g. "2026-11" while it is December
  private previousMonth(): string {
    const d = new Date();
    d.setDate(1);
    d.setMonth(d.getMonth() - 1);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
  }
}