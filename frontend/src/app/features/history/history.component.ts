import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, finalize } from 'rxjs';
import { ApiError, StateHistoryEntry } from '../../core/models/shelly.models';
import { ShellyApiService } from '../../core/services/shelly-api.service';
import { ShellyEventsService } from '../../core/services/shelly-events.service';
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
  private readonly events = inject(ShellyEventsService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly entries = signal<StateHistoryEntry[]>([]);
  protected readonly limit = signal(100);
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly exporting = signal(false);

  constructor() {
    this.refresh();

    this.events.state$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.refresh());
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

  protected exportCsv(): void {
    this.exporting.set(true);
    this.api
      .exportHistoryCsv(10000)
      .pipe(
        finalize(() => this.exporting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (blob) => this.download(blob, 'shelly-history.csv'),
        error: () => this.errorMessage.set('Nie udało się wyeksportować historii.'),
      });
  }

  protected outputStatus(entry: StateHistoryEntry): string {
    return entry.output === null ? 'UNKNOWN' : entry.output ? 'ON' : 'OFF';
  }

  protected onlineStatus(entry: StateHistoryEntry): string {
    return entry.online === null ? 'UNKNOWN' : entry.online ? 'ONLINE' : 'OFFLINE';
  }

  private download(blob: Blob, filename: string): void {
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = filename;
    anchor.click();
    URL.revokeObjectURL(url);
  }
}
