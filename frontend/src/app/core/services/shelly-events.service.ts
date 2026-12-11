import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { Subject } from 'rxjs';
import { RpcExchange, ShellySnapshot, WebSocketConnectionState } from '../models/shelly.models';

/**
 * Nasłuchuje strumienia SSE `/api/shelly/events`.
 *
 * <p>Przeglądarka automatycznie wznawia połączenie po zerwaniu; sygnał
 * {@link connected} pokazuje bieżący stan kanału, a zdarzenia trafiają do
 * sygnałów i subjectów wykorzystywanych przez komponenty.</p>
 */
@Injectable({ providedIn: 'root' })
export class ShellyEventsService {
  private readonly destroyRef = inject(DestroyRef);
  private source: EventSource | null = null;

  readonly connected = signal(false);
  readonly snapshot = signal<ShellySnapshot | null>(null);
  readonly webSocketState = signal<WebSocketConnectionState | null>(null);

  readonly state$ = new Subject<ShellySnapshot>();
  readonly rpc$ = new Subject<RpcExchange>();

  constructor() {
    this.open();
    this.destroyRef.onDestroy(() => {
      this.source?.close();
      this.state$.complete();
      this.rpc$.complete();
    });
  }

  private open(): void {
    if (typeof EventSource === 'undefined') {
      return;
    }

    const source = new EventSource('/api/shelly/events');
    source.onopen = () => this.connected.set(true);
    source.onerror = () => this.connected.set(false);

    source.addEventListener('state', (event) => {
      const snapshot = this.parse<ShellySnapshot>(event);
      if (snapshot) {
        this.snapshot.set(snapshot);
        this.state$.next(snapshot);
      }
    });

    source.addEventListener('rpc', (event) => {
      const exchange = this.parse<RpcExchange>(event);
      if (exchange) {
        this.rpc$.next(exchange);
      }
    });

    source.addEventListener('ws', (event) => {
      const state = this.parse<WebSocketConnectionState>(event);
      if (state) {
        this.webSocketState.set(state);
      }
    });

    this.source = source;
  }

  private parse<T>(event: Event): T | null {
    try {
      return JSON.parse((event as MessageEvent<string>).data) as T;
    } catch {
      return null;
    }
  }
}
