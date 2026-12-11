import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { ShellySnapshot } from '../../../core/models/shelly.models';
import { StatusBadgeComponent } from '../../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-device-status-card',
  imports: [
    DatePipe,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatSlideToggleModule,
    StatusBadgeComponent,
  ],
  templateUrl: './device-status-card.component.html',
  styleUrl: './device-status-card.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeviceStatusCardComponent {
  readonly snapshot = input<ShellySnapshot | null>(null);
  readonly loading = input(false);
  readonly actionLoading = input(false);

  readonly refresh = output<void>();
  readonly powerChange = output<boolean>();

  protected readonly onlineStatus = computed(() => {
    const online = this.snapshot()?.online;
    return online === null || online === undefined ? 'UNKNOWN' : online ? 'ONLINE' : 'OFFLINE';
  });

  protected readonly outputStatus = computed(() => {
    const output = this.snapshot()?.output;
    return output === null || output === undefined ? 'UNKNOWN' : output ? 'ON' : 'OFF';
  });

  protected onToggle(checked: boolean): void {
    this.powerChange.emit(checked);
  }
}
