import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, finalize, forkJoin, interval, of, switchMap } from 'rxjs';
import {
  HealthResponse,
  OpenApiInfoResponse,
  ShellyAvailability,
} from '../../core/models/shelly.models';
import { ShellyApiService } from '../../core/services/shelly-api.service';
import { ShellyEventsService } from '../../core/services/shelly-events.service';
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
  private readonly events = inject(ShellyEventsService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly health = signal<HealthResponse | null>(null);
  protected readonly wsConnection = this.events.webSocketState;
  protected readonly liveConnected = this.events.connected;
  protected readonly openApi = signal<OpenApiInfoResponse | null>(null);
  protected readonly availabilityRange = signal<'24h' | '7d'>('24h');
  protected readonly availability = signal<ShellyAvailability | null>(null);
  protected readonly loading = signal(false);
  protected readonly lastRefresh = signal<Date | null>(null);
  protected readonly errorMessage = signal<string | null>(null);

  constructor() {
    this.refresh();

    interval(30_000)
      .pipe(
        switchMap(() =>
          forkJoin({
            health: this.api.getHealth().pipe(catchError(() => of(null))),
            openApi: this.api.getOpenApiInfo().pipe(catchError(() => of(null))),
            availability: this.api.getAvailability(this.availabilityRange()).pipe(catchError(() => of(null))),
          }),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.applyHealth(result.health, result.openApi);
        this.availability.set(result.availability);
      });
  }

  protected refresh(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    forkJoin({
      health: this.api.getHealth().pipe(catchError(() => of(null))),
      openApi: this.api.getOpenApiInfo().pipe(catchError(() => of(null))),
      availability: this.api.getAvailability(this.availabilityRange()).pipe(catchError(() => of(null))),
    })
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.applyHealth(result.health, result.openApi);
        this.availability.set(result.availability);
      });
  }

  protected healthStatus(): string {
    return this.health()?.status === 'UP' ? 'ONLINE' : 'OFFLINE';
  }

  protected wsStatus(): string {
    return this.wsConnection()?.connected ? 'ONLINE' : 'OFFLINE';
  }

  protected sseStatus(): string {
    return this.liveConnected() ? 'ONLINE' : 'OFFLINE';
  }

  protected selectAvailabilityRange(event: Event): void {
    const range = (event.target as HTMLSelectElement).value as '24h' | '7d';
    this.availabilityRange.set(range);
    this.refresh();
  }

  protected availabilityPercentage(): string {
    const percentage = this.availability()?.onlinePercentage;
    return percentage === undefined ? '—' : `${percentage.toFixed(2)}%`;
  }

  private applyHealth(
    health: HealthResponse | null,
    openApi: OpenApiInfoResponse | null,
  ): void {
    this.health.set(health);
    this.openApi.set(openApi);
    this.lastRefresh.set(new Date());

    if (!health && !openApi) {
      this.errorMessage.set('Brak połączenia z backendem.');
    } else {
      this.errorMessage.set(null);
    }
  }
}
