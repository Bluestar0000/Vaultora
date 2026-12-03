import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

export type Role = 'CUSTOMER' | 'ADMIN';

export interface AuthResponse {
  token: string;
  role: Role;
  customerId: number | null;
  expiresInSeconds: number;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  phone: string;
  address: string;
  password: string;
}

interface Session {
  token: string;
  role: Role;
  customerId: number | null;
  expiresAt: number;
}

const KEY = 'vaultora.session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(this.load());

  readonly isLoggedIn = computed(() => this.session() !== null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly role = computed(() => this.session()?.role ?? null);
  readonly customerId = computed(() => this.session()?.customerId ?? null);

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/login', { email, password })
      .pipe(tap((r) => this.start(r)));
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/register', request)
      .pipe(tap((r) => this.start(r)));
  }

  logout(): void {
    this.session.set(null);
    sessionStorage.removeItem(KEY);
    this.router.navigateByUrl('/login');
  }

  private start(r: AuthResponse): void {
    const s: Session = {
      token: r.token,
      role: r.role,
      customerId: r.customerId,
      expiresAt: Date.now() + r.expiresInSeconds * 1000,
    };
    this.session.set(s);
    sessionStorage.setItem(KEY, JSON.stringify(s));
  }

  private load(): Session | null {
    try {
      const raw = sessionStorage.getItem(KEY);
      if (!raw) {
        return null;
      }
      const s = JSON.parse(raw) as Session;
      return s.expiresAt > Date.now() ? s : null;
    } catch {
      return null;
    }
  }
}