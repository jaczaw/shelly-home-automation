import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, finalize, forkJoin, interval, of, startWith, switchMap } from 'rxjs';
import {
  HealthResponse,
  OpenApiInfoResponse,
  WebSocketConnectionState,
} from '../../core/models/shelly.models';
import { ShellyApiService } from '../../core/services/shelly-api.service';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-diagnostics',
  imports: [
    DatePipe,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
    StatusBadgeComponent,
  ],
  templateUrl: './diagnostics.component.html',
  styleUrl: './diagnostics.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DiagnosticsComponent {
  private readonly api = inject(ShellyApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly health = signal<HealthResponse | null>(null);
  protected readonly wsConnection = signal<WebSocketConnectionState | null>(null);
  protected readonly openApi = signal<OpenApiInfoResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly lastRefresh = signal<Date | null>(null);
  protected readonly errorMessage = signal<string | null>(null);

  constructor() {
    interval(10_000)
      .pipe(
        startWith(0),
        switchMap(() =>
          forkJoin({
            health: this.api.getHealth().pipe(catchError(() => of(null))),
            ws: this.api.getWebSocketConnection().pipe(catchError(() => of(null))),
            openApi: this.api.getOpenApiInfo().pipe(catchError(() => of(null))),
          }),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.health.set(result.health);
        this.wsConnection.set(result.ws);
        this.openApi.set(result.openApi);
        this.lastRefresh.set(new Date());
        if (!result.health && !result.ws && !result.openApi) {
          this.errorMessage.set('Brak połączenia z backendem.');
        } else {
          this.errorMessage.set(null);
        }
      });
  }

  protected refresh(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    forkJoin({
      health: this.api.getHealth().pipe(catchError(() => of(null))),
      ws: this.api.getWebSocketConnection().pipe(catchError(() => of(null))),
      openApi: this.api.getOpenApiInfo().pipe(catchError(() => of(null))),
    })
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.health.set(result.health);
        this.wsConnection.set(result.ws);
        this.openApi.set(result.openApi);
        this.lastRefresh.set(new Date());

        if (!result.health && !result.ws && !result.openApi) {
          this.errorMessage.set('Brak połączenia z backendem.');
        }
      });
  }

  protected healthStatus(): string {
    return this.health()?.status === 'UP' ? 'ONLINE' : 'OFFLINE';
  }

  protected wsStatus(): string {
    return this.wsConnection()?.connected ? 'ONLINE' : 'OFFLINE';
  }
}
