import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTabsModule } from '@angular/material/tabs';
import { WebSocketConnectionState } from '../../../core/models/shelly.models';
import { StatusBadgeComponent } from '../../../shared/components/status-badge/status-badge.component';

@Component({
  selector: 'app-transport-panel',
  imports: [
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTabsModule,
    StatusBadgeComponent,
  ],
  templateUrl: './transport-panel.component.html',
  styleUrl: './transport-panel.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TransportPanelComponent {
  readonly actionLoading = input<string | null>(null);
  readonly wsConnection = input<WebSocketConnectionState | null>(null);
  readonly lastResult = input<string | null>(null);
  readonly lastResultTitle = input('Ostatnia odpowiedź');

  readonly mqttAction = output<'on' | 'off' | 'status'>();
  readonly httpAction = output<'on' | 'off' | 'status'>();
  readonly wsAction = output<'on' | 'off' | 'status'>();
  readonly refreshConnection = output<void>();

  protected readonly wsStatus = computed(() =>
    this.wsConnection()?.connected ? 'ONLINE' : 'OFFLINE',
  );

  protected isBusy(prefix: string): boolean {
    return this.actionLoading()?.startsWith(prefix) ?? false;
  }

  protected isAnyBusy(): boolean {
    return this.actionLoading() !== null;
  }
}
