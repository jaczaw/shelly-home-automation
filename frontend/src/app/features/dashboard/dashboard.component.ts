import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, finalize, of, switchMap, throwError } from 'rxjs';
import {
  ApiError,
  RpcCommand,
  RpcExchange,
  RpcResult,
} from '../../core/models/shelly.models';
import { NotificationService } from '../../core/services/notification.service';
import { RpcPollingService } from '../../core/services/rpc-polling.service';
import { ShellyApiService } from '../../core/services/shelly-api.service';
import { ShellyEventsService } from '../../core/services/shelly-events.service';
import {
  JsonViewerDialogComponent,
  JsonViewerDialogData,
} from '../../shared/components/json-viewer-dialog/json-viewer-dialog.component';
import { DeviceStatusCardComponent } from './device-status-card/device-status-card.component';
import { RpcListComponent, RpcPayloadEvent } from './rpc-list/rpc-list.component';
import { TransportPanelComponent } from './transport-panel/transport-panel.component';

type MqttAction = 'on' | 'off' | 'status';
type HttpAction = 'on' | 'off' | 'status';
type WsAction = 'on' | 'off' | 'status';

@Component({
  selector: 'app-dashboard',
  imports: [
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    DeviceStatusCardComponent,
    TransportPanelComponent,
    RpcListComponent,
  ],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardComponent {
  private readonly api = inject(ShellyApiService);
  private readonly polling = inject(RpcPollingService);
  private readonly notifications = inject(NotificationService);
  private readonly events = inject(ShellyEventsService);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly snapshot = this.events.snapshot;
  protected readonly wsConnection = this.events.webSocketState;
  protected readonly liveConnected = this.events.connected;
  protected readonly rpcExchanges = signal<RpcExchange[]>([]);
  protected readonly loading = signal(false);
  protected readonly actionLoading = signal<string | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly lastResult = signal<string | null>(null);
  protected readonly lastResultTitle = signal('Ostatnia odpowiedź');
  protected readonly exporting = signal(false);

  constructor() {
    this.refreshAll();

    this.events.rpc$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((exchange) => this.upsertRpc(exchange));
  }

  protected refreshAll(): void {
    this.refreshSnapshot();
    this.refreshWsConnection();
  }

  protected refreshSnapshot(): void {
    this.loading.set(true);
    this.api
      .getSnapshot()
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (snapshot) => {
          this.snapshot.set(snapshot);
          this.errorMessage.set(null);
        },
        error: (error: unknown) => this.fail(error),
      });
  }

  protected refreshWsConnection(): void {
    this.api
      .getWebSocketConnection()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (state) => this.wsConnection.set(state),
        error: () => this.wsConnection.set(null),
      });
  }

  protected onPowerChange(on: boolean): void {
    this.runMqtt(on ? 'on' : 'off');
  }

  protected runMqtt(action: MqttAction): void {
    if (this.actionLoading() !== null) {
      return;
    }

    this.actionLoading.set(`mqtt-${action}`);
    this.errorMessage.set(null);

    const request$ =
      action === 'on'
        ? this.api.turnOnViaMqtt()
        : action === 'off'
          ? this.api.turnOffViaMqtt()
          : this.api.requestStatusViaMqtt();

    request$
      .pipe(
        switchMap((command) => {
          this.showCommand(command);
          this.notifications.info(
            `Opublikowano ${command.method}. Oczekiwanie na odpowiedź urządzenia…`,
          );
          return this.watchWithFallback(command.requestId);
        }),
        finalize(() => this.actionLoading.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (exchange) => {
          this.upsertRpc(exchange);
          this.showExchange(exchange);

          if (exchange.status === 'COMPLETED') {
            this.notifications.success('Urządzenie potwierdziło wykonanie polecenia.');
            this.refreshSnapshot();
          } else {
            this.notifications.error(
              exchange.errorMessage ?? `Polecenie zakończone statusem ${exchange.status}.`,
            );
          }
        },
        error: (error: unknown) => this.fail(error),
      });
  }

  protected runHttp(action: HttpAction): void {
    if (this.actionLoading() !== null) {
      return;
    }

    this.actionLoading.set(`http-${action}`);
    this.errorMessage.set(null);

    const request$ =
      action === 'on'
        ? this.api.turnOnViaHttp()
        : action === 'off'
          ? this.api.turnOffViaHttp()
          : this.api.getStatusViaHttp();

    request$
      .pipe(
        finalize(() => this.actionLoading.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          this.lastResultTitle.set(`Odpowiedź HTTP — ${action}`);
          this.lastResult.set(response);
          this.notifications.success('Otrzymano odpowiedź HTTP RPC.');
          this.refreshSnapshot();
        },
        error: (error: unknown) => this.fail(error),
      });
  }

  protected runWebSocket(action: WsAction): void {
    if (this.actionLoading() !== null) {
      return;
    }

    this.actionLoading.set(`ws-${action}`);
    this.errorMessage.set(null);

    const request$ =
      action === 'on'
        ? this.api.turnOnViaWebSocket()
        : action === 'off'
          ? this.api.turnOffViaWebSocket()
          : this.api.getStatusViaWebSocket();

    request$
      .pipe(
        finalize(() => this.actionLoading.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (result) => {
          this.showWebSocketResult(result);
          if (result.status === 'COMPLETED') {
            this.notifications.success('WebSocket RPC zakończone powodzeniem.');
          } else {
            this.notifications.error(result.error ?? `Status: ${result.status}`);
          }
          this.refreshSnapshot();
          this.refreshWsConnection();
        },
        error: (error: unknown) => this.fail(error),
      });
  }

  protected openPayload(event: RpcPayloadEvent): void {
    const data: JsonViewerDialogData = {
      title: event.title,
      payload: event.payload,
    };
    this.dialog.open(JsonViewerDialogComponent, {
      width: 'min(760px, 92vw)',
      maxHeight: '85vh',
      data,
    });
  }

  protected dismissError(): void {
    this.errorMessage.set(null);
  }

  protected exportRpcCsv(): void {
    this.exporting.set(true);
    this.api
      .exportRpcCsv(10000)
      .pipe(
        finalize(() => this.exporting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (blob) => {
          const url = URL.createObjectURL(blob);
          const anchor = document.createElement('a');
          anchor.href = url;
          anchor.download = 'shelly-rpc-exchanges.csv';
          anchor.click();
          URL.revokeObjectURL(url);
        },
        error: () => this.notifications.error('Nie udało się wyeksportować wymian RPC.'),
      });
  }

  private watchWithFallback(requestId: number) {
    return this.polling.watch(requestId).pipe(
      catchError((error: unknown) =>
        this.api.getRpcExchange(requestId).pipe(
          catchError(() => of(null)),
          switchMap((exchange) => {
            if (exchange) {
              this.upsertRpc(exchange);
            }
            return throwError(() => error);
          }),
        ),
      ),
    );
  }

  private showCommand(command: RpcCommand): void {
    this.lastResultTitle.set(`Polecenie MQTT #${command.requestId}`);
    this.lastResult.set(JSON.stringify(command, null, 2));
  }

  private showExchange(exchange: RpcExchange): void {
    this.lastResultTitle.set(`RPC ${exchange.transport} #${exchange.requestId}`);
    this.lastResult.set(
      exchange.responsePayload ?? exchange.errorMessage ?? JSON.stringify(exchange, null, 2),
    );
  }

  private showWebSocketResult(result: RpcResult): void {
    this.lastResultTitle.set(`WebSocket RPC #${result.requestId}`);
    this.lastResult.set(result.response ?? result.error ?? JSON.stringify(result, null, 2));
  }

  private upsertRpc(exchange: RpcExchange): void {
    this.rpcExchanges.update((current) => [
      exchange,
      ...current.filter((item) => item.requestId !== exchange.requestId),
    ].slice(0, 10));
  }

  private fail(error: unknown): void {
    const message = error instanceof ApiError ? error.message : 'Wystąpił nieoczekiwany błąd.';
    const details = error instanceof ApiError ? error.details : undefined;
    this.errorMessage.set(details ? `${message} ${details}` : message);
    this.notifications.error(message);
  }
}
