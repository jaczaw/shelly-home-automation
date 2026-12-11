import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { ApiError, RpcErrorResponse } from '../models/shelly.models';

export const errorInterceptor: HttpInterceptorFn = (request, next) =>
  next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        return throwError(() => toApiError(error));
      }
      return throwError(() => error);
    }),
  );

function toApiError(error: HttpErrorResponse): ApiError {
  if (error.status === 0) {
    return new ApiError(
      0,
      'Brak połączenia z backendem. Sprawdź, czy aplikacja Spring Boot działa.',
    );
  }

  const payload = error.error;
  if (isRpcErrorResponse(payload)) {
    return new ApiError(error.status, payload.error || payload.status, payload.status);
  }

  if (typeof payload === 'string' && payload.trim().length > 0) {
    return new ApiError(error.status, messageForStatus(error.status), payload);
  }

  return new ApiError(error.status, messageForStatus(error.status));
}

function isRpcErrorResponse(value: unknown): value is RpcErrorResponse {
  return (
    typeof value === 'object' &&
    value !== null &&
    'status' in value &&
    'error' in value &&
    typeof (value as RpcErrorResponse).error === 'string'
  );
}

function messageForStatus(status: number): string {
  switch (status) {
    case 404:
      return 'Nie znaleziono żądanego zasobu.';
    case 502:
      return 'Urządzenie Shelly zwróciło błąd RPC.';
    case 503:
      return 'Nie udało się wysłać polecenia do urządzenia.';
    case 504:
      return 'Urządzenie nie odpowiedziało w wymaganym czasie.';
    default:
      return `Wystąpił błąd API (HTTP ${status}).`;
  }
}
