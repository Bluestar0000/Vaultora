import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Account, AccountStatus } from './api.service';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminSummary {
  customers: number;
  accounts: number;
  activeAccounts: number;
  frozenAccounts: number;
  closedAccounts: number;
}

export interface Customer {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  address: string | null;
  status: string;
}

export interface InterestRunResult {
  month: string;
  accountsChecked: number;
  accountsPaid: number;
}

export type AccountAction = 'freeze' | 'unfreeze' | 'close';

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);

  summary(): Observable<AdminSummary> {
    return this.http.get<AdminSummary>('/api/admin/summary');
  }

  accounts(status: AccountStatus | '', page: number, size: number): Observable<PageResponse<Account>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<PageResponse<Account>>('/api/admin/accounts', { params });
  }

  customers(page: number, size: number): Observable<PageResponse<Customer>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<Customer>>('/api/admin/customers', { params });
  }

  changeStatus(action: AccountAction, accountId: number): Observable<Account> {
    return this.http.post<Account>(`/api/admin/accounts/${accountId}/${action}`, {});
  }

  runInterest(month: string): Observable<InterestRunResult> {
    const params = new HttpParams().set('month', month);
    return this.http.post<InterestRunResult>('/api/admin/interest/run', {}, { params });
  }
}