import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RpcExchange } from '../../../core/models/shelly.models';
import { StatusBadgeComponent } from '../../../shared/components/status-badge/status-badge.component';

export interface RpcPayloadEvent {
  title: string;
  payload: string;
}

@Component({
  selector: 'app-rpc-list',
  imports: [DatePipe, MatButtonModule, MatCardModule, MatIconModule, StatusBadgeComponent],
  templateUrl: './rpc-list.component.html',
  styleUrl: './rpc-list.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RpcListComponent {
  readonly rpcExchanges = input<RpcExchange[]>([]);
  readonly loading = input(false);

  readonly viewPayload = output<RpcPayloadEvent>();

  protected openRequest(exchange: RpcExchange): void {
    this.viewPayload.emit({
      title: `Żądanie RPC #${exchange.requestId}`,
      payload: exchange.requestPayload ?? 'Brak payloadu żądania.',
    });
  }

  protected openResponse(exchange: RpcExchange): void {
    this.viewPayload.emit({
      title: `Odpowiedź RPC #${exchange.requestId}`,
      payload:
        exchange.responsePayload ??
        exchange.errorMessage ??
        'Brak odpowiedzi — żądanie nadal oczekuje lub zakończyło się timeoutem.',
    });
  }
}
