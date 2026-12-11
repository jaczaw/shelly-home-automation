import { Injectable, inject } from '@angular/core';
import {
  EmptyError,
  Observable,
  catchError,
  filter,
  first,
  of,
  switchMap,
  takeUntil,
  throwError,
  timer,
} from 'rxjs';
import { ApiError, RpcExchange, isTerminalStatus } from '../models/shelly.models';
import { ShellyApiService } from './shelly-api.service';

@Injectable({ providedIn: 'root' })
export class RpcPollingService {
  private readonly api = inject(ShellyApiService);

  /**
   * Odpytuje `/rpc/{id}` aż do statusu końcowego. Limit czasu liczy się od
   * subskrypcji, więc seria statusów `PENDING` również kończy się timeoutem.
   */
  watch(requestId: number, timeoutMs = 12_000): Observable<RpcExchange> {
    return timer(0, 750).pipe(
      switchMap(() =>
        this.api.getRpcExchange(requestId).pipe(
          catchError((error: unknown) => {
            if (error instanceof ApiError && error.status === 404) {
              return of(null);
            }
            return throwError(() => error);
          }),
        ),
      ),
      filter((exchange): exchange is RpcExchange => exchange !== null),
      takeUntil(timer(timeoutMs)),
      first((exchange) => isTerminalStatus(exchange.status)),
      catchError((error: unknown) => {
        if (error instanceof EmptyError) {
          return throwError(
            () => new ApiError(504, 'Nie otrzymano statusu końcowego RPC w wymaganym czasie.'),
          );
        }
        return throwError(() => error);
      }),
    );
  }
}
