import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./pages/login/login').then((m) => m.Login),
  },
  {
    path: 'dashboard',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'money',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/money/money').then((m) => m.Money),
  },
  {
    path: 'statement/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/statement/statement').then((m) => m.Statement),
  },
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: '**', redirectTo: 'dashboard' },
];