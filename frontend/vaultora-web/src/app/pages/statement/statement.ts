import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Account, ApiService, StatementEntry } from '../../core/api.service';
import { errorMessage } from '../../core/errors';

@Component({
  selector: 'app-statement',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './statement.html',
  styleUrl: './statement.scss',
})
export class Statement implements OnInit {
  private readonly api = inject(ApiService);
  private readonly route = inject(ActivatedRoute);

  protected readonly accountId = Number(this.route.snapshot.paramMap.get('id'));
  protected readonly size = 10;

  protected readonly account = signal<Account | null>(null);
  protected readonly rows = signal<StatementEntry[]>([]);
  protected readonly page = signal(0);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly hasNext = computed(() => this.rows().length === this.size);

  ngOnInit(): void {
    this.api.account(this.accountId).subscribe({
      next: (a) => this.account.set(a),
      error: (e: unknown) => this.error.set(errorMessage(e)),
    });
    this.load();
  }

  protected apply(): void {
    this.page.set(0);
    this.load();
  }

  protected go(delta: number): void {
    this.page.update((p) => Math.max(0, p + delta));
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    this.api.statement(this.accountId, this.from(), this.to(), this.page(), this.size).subscribe({
      next: (list) => {
        this.rows.set(list);
        this.error.set('');
        this.loading.set(false);
      },
      error: (e: unknown) => {
        this.error.set(errorMessage(e));
        this.rows.set([]);
        this.loading.set(false);
      },
    });
  }
}