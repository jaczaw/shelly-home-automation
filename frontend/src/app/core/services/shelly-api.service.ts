import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  HealthResponse,
  OpenApiInfoResponse,
  RpcCommand,
  RpcExchange,
  RpcResult,
  ShellyAvailability,
  ShellySnapshot,
  StateHistoryEntry,
  WebSocketConnectionState,
} from '../models/shelly.models';

@Injectable({ providedIn: 'root' })
export class ShellyApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/shelly';

  turnOnViaMqtt(): Observable<RpcCommand> {
    return this.http.post<RpcCommand>(`${this.baseUrl}/on`, null);
  }

  turnOffViaMqtt(): Observable<RpcCommand> {
    return this.http.post<RpcCommand>(`${this.baseUrl}/off`, null);
  }

  requestStatusViaMqtt(): Observable<RpcCommand> {
    return this.http.post<RpcCommand>(`${this.baseUrl}/status/request`, null);
  }

  getSnapshot(): Observable<ShellySnapshot> {
    return this.http.get<ShellySnapshot>(`${this.baseUrl}/status`);
  }

  getRpcExchange(requestId: number): Observable<RpcExchange> {
    return this.http.get<RpcExchange>(`${this.baseUrl}/rpc/${requestId}`);
  }

  getHistory(limit = 100): Observable<StateHistoryEntry[]> {
    return this.http.get<StateHistoryEntry[]>(`${this.baseUrl}/history`, {
      params: { limit },
    });
  }

  exportHistoryCsv(limit = 1000): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/history/export`, {
      params: { limit },
      responseType: 'blob',
    });
  }

  exportRpcCsv(limit = 1000): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/rpc/export`, {
      params: { limit },
      responseType: 'blob',
    });
  }

  getAvailability(range = '24h'): Observable<ShellyAvailability> {
    return this.http.get<ShellyAvailability>(`${this.baseUrl}/availability`, {
      params: { range },
    });
  }

  turnOnViaHttp(): Observable<string> {
    return this.http.post(`${this.baseUrl}/rest/on`, null, { responseType: 'text' });
  }

  turnOffViaHttp(): Observable<string> {
    return this.http.post(`${this.baseUrl}/rest/off`, null, { responseType: 'text' });
  }

  getStatusViaHttp(): Observable<string> {
    return this.http.get(`${this.baseUrl}/rest/status`, { responseType: 'text' });
  }

  getDeviceInfo(): Observable<string> {
    return this.http.get(`${this.baseUrl}/device-info`, { responseType: 'text' });
  }

  getSystemStatus(): Observable<string> {
    return this.http.get(`${this.baseUrl}/sys-status`, { responseType: 'text' });
  }

  getDeviceStatus(): Observable<string> {
    return this.http.get(`${this.baseUrl}/device-status`, { responseType: 'text' });
  }

  turnOnViaWebSocket(): Observable<RpcResult> {
    return this.http.post<RpcResult>(`${this.baseUrl}/ws/on`, null);
  }

  turnOffViaWebSocket(): Observable<RpcResult> {
    return this.http.post<RpcResult>(`${this.baseUrl}/ws/off`, null);
  }

  getStatusViaWebSocket(): Observable<RpcResult> {
    return this.http.post<RpcResult>(`${this.baseUrl}/ws/status`, null);
  }

  getWebSocketConnection(): Observable<WebSocketConnectionState> {
    return this.http.get<WebSocketConnectionState>(`${this.baseUrl}/ws/connection`);
  }

  getHealth(): Observable<HealthResponse> {
    return this.http.get<HealthResponse>('/actuator/health');
  }

  getOpenApiInfo(): Observable<OpenApiInfoResponse> {
    return this.http.get<OpenApiInfoResponse>('/v3/api-docs');
  }
}
