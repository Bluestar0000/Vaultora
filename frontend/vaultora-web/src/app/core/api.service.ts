import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type AccountType = 'SAVINGS' | 'CURRENT';
export type AccountStatus = 'ACTIVE' | 'FROZEN' | 'CLOSED';

export interface Account {
  id: number;
  accountNumber: string;
  accountType: AccountType;
  balance: number;
  status: AccountStatus;
  customerId: number;
}

export interface StatementEntry {
  transactionId: number;
  referenceNumber: string;
  createdAt: string;
  type: string;
  direction: 'DEBIT' | 'CREDIT';
  amount: number;
  description: string | null;
  runningBalance: number;
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  myAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>('/api/accounts/mine');
  }

  account(id: number): Observable<Account> {
    return this.http.get<Account>(`/api/accounts/${id}`);
  }

  openAccount(customerId: number, accountType: AccountType, initialDeposit: number): Observable<Account> {
    return this.http.post<Account>('/api/accounts', { customerId, accountType, initialDeposit });
  }

    deposit(id: number, amount: number, key: string): Observable<Account> {
    return this.http.post<Account>(`/api/accounts/${id}/deposit`, { amount }, {
      headers: { 'Idempotency-Key': key },
    });
  }

  withdraw(id: number, amount: number, key: string): Observable<Account> {
    return this.http.post<Account>(`/api/accounts/${id}/withdraw`, { amount }, {
      headers: { 'Idempotency-Key': key },
    });
  }

  transfer(fromAccountId: number, toAccountNumber: string, amount: number, key: string): Observable<Account> {
    return this.http.post<Account>('/api/accounts/transfer', { fromAccountId, toAccountNumber, amount }, {
      headers: { 'Idempotency-Key': key },
    });
  }

  statement(id: number, from: string, to: string, page: number, size: number): Observable<StatementEntry[]> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (from) {
      params = params.set('from', from);
    }
    if (to) {
      params = params.set('to', to);
    }
    return this.http.get<StatementEntry[]>(`/api/accounts/${id}/statement`, { params });
  }
}