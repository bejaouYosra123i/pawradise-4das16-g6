import { HttpErrorResponse } from '@angular/common/http';

export interface AppError {
  status: number;
  message: string;
}

export function mapError(err: HttpErrorResponse): AppError {
  const body = err.error;
  const message =
    typeof body === 'string' ? body
    : body?.error ?? body?.message ?? err.message ?? 'Unknown error';
  return { status: err.status, message };
}
