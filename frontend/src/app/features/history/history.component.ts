import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, EMPTY, finalize, interval, startWith, switchMap } from 'rxjs';
import { ApiError, StateHistoryEntry } from '../../core/models/shelly.models';
import { ShellyApiService } from '../../core/services/shelly-api.service';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-history',
  imports: [
    DatePipe,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
    StatusBadgeComponent,
  ],
  templateUrl: './history.component.html',
  styleUrl: './history.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HistoryComponent {
  private readonly api = inject(ShellyApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly entries = signal<StateHistoryEntry[]>([]);
  protected readonly limit = signal(100);
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  constructor() {
    interval(10_000)
      .pipe(
        startWith(0),
        switchMap(() => this.api.getHistory(this.limit()).pipe(catchError(() => EMPTY))),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((entries) => this.entries.set(entries));
  }

  protected refresh(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.api
      .getHistory(this.limit())
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (entries) => this.entries.set(entries),
        error: (error: unknown) =>
          this.errorMessage.set(
            error instanceof ApiError ? error.message : 'Nie udało się pobrać historii.',
          ),
      });
  }

  protected onLimitChange(event: Event): void {
    const value = Number((event.target as HTMLSelectElement).value);
    this.limit.set(value);
    this.refresh();
  }

  protected outputStatus(entry: StateHistoryEntry): string {
    return entry.output === null ? 'UNKNOWN' : entry.output ? 'ON' : 'OFF';
  }

  protected onlineStatus(entry: StateHistoryEntry): string {
    return entry.online === null ? 'UNKNOWN' : entry.online ? 'ONLINE' : 'OFFLINE';
  }
}
