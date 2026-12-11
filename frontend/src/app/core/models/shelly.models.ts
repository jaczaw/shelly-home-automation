export type RpcExchangeStatus =
  | 'PENDING'
  | 'COMPLETED'
  | 'ERROR'
  | 'TIMEOUT'
  | 'PUBLISH_FAILED'
  | 'SEND_FAILED';

export type Transport = 'MQTT' | 'HTTP' | 'WEBSOCKET';

export interface RpcCommand {
  requestId: number;
  method: string;
  requestedAt: string;
  message: string;
}

export interface RpcResult {
  requestId: number;
  status: RpcExchangeStatus;
  response: string | null;
  error: string | null;
  completedAt: string | null;
}

export interface RpcExchange {
  requestId: number;
  transport: 'MQTT' | 'WEBSOCKET';
  deviceId: string;
  method: string;
  requestPayload: string | null;
  responsePayload: string | null;
  status: RpcExchangeStatus;
  errorMessage: string | null;
  requestedAt: string;
  completedAt: string | null;
}

export interface ShellySnapshot {
  output: boolean | null;
  online: boolean | null;
  lastTopic: string | null;
  lastMessage: string | null;
  lastUpdate: string | null;
}

export interface StateHistoryEntry {
  id: number;
  deviceId: string;
  component: string;
  output: boolean | null;
  online: boolean | null;
  topic: string;
  payload: string;
  observedAt: string;
}

export interface ShellyOutage {
  from: string;
  to: string;
  durationSeconds: number;
}

export interface ShellyAvailability {
  range: string;
  from: string;
  to: string;
  onlinePercentage: number;
  currentOnline: boolean | null;
  outages: ShellyOutage[];
}

export interface ShellyDeviceInfo {
  id?: string;
  mac?: string;
  model?: string;
  gen?: number;
  fw_id?: string;
  ver?: string;
  app?: string;
  uptime?: number;
}

export interface ShellySystemStatus {
  uptime?: number;
  restart_count?: number;
  restart_required?: boolean;
  ram_free?: number;
  ram_size?: number;
  cfg_rev?: number;
  tmp?: { tC?: number; tF?: number };
  wifi?: {
    sta?: { rssi?: number; ssid?: string; ip?: string; status?: string };
    sta_ip?: string;
    rssi?: number;
    ssid?: string;
    status?: string;
  };
  'switch:0'?: { temperature?: { tC?: number; tF?: number }; counts?: Record<string, number> };
}

export interface WebSocketConnectionState {
  connected: boolean;
  url: string;
  lastError: string | null;
}

export interface RpcErrorResponse {
  status: string;
  error: string;
}

export interface HealthResponse {
  status: string;
}

export interface OpenApiInfoResponse {
  info?: {
    title?: string;
    version?: string;
    description?: string;
  };
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly details?: string,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export function isTerminalStatus(status: RpcExchangeStatus): boolean {
  return status !== 'PENDING';
}

export function isSuccessStatus(status: RpcExchangeStatus): boolean {
  return status === 'COMPLETED';
}
