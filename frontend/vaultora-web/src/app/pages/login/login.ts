import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/errors';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly mode = signal<'login' | 'register'>('login');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    fullName: [''],
    phone: [''],
    address: [''],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
  });

  protected setMode(mode: 'login' | 'register'): void {
    this.mode.set(mode);
    this.error.set('');
    const rules = mode === 'register' ? [Validators.required] : [];
    for (const name of ['fullName', 'phone'] as const) {
      this.form.controls[name].setValidators(rules);
      this.form.controls[name].updateValueAndValidity();
    }
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const v = this.form.getRawValue();

    const call =
      this.mode() === 'login'
        ? this.auth.login(v.email, v.password)
        : this.auth.register({
            fullName: v.fullName,
            email: v.email,
            phone: v.phone,
            address: v.address,
            password: v.password,
          });

    call.subscribe({
      next: () => this.router.navigateByUrl(this.auth.role() === 'ADMIN' ? '/admin' : '/dashboard'),
      error: (e: unknown) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}