import { HttpErrorResponse } from '@angular/common/http';

export function errorMessage(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) {
      return 'Cannot reach the server. Is the backend running?';
    }
    return e.error?.message ?? `Request failed (${e.status})`;
  }
  return 'Something went wrong';
}