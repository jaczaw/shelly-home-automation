import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ShellyApiService } from './shelly-api.service';

describe('ShellyApiService', () => {
  let service: ShellyApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ShellyApiService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ShellyApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('should turn on the relay through MQTT', () => {
    service.turnOnViaMqtt().subscribe();

    const request = http.expectOne('/api/shelly/on');
    expect(request.request.method).toBe('POST');
    request.flush({
      requestId: 10,
      method: 'Switch.Set',
      requestedAt: '2026-12-11T10:00:00Z',
      message: 'queued',
    });
  });

  it('should request history with the limit parameter', () => {
    service.getHistory(50).subscribe();

    const request = http.expectOne('/api/shelly/history?limit=50');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('should return raw text from the HTTP RPC status endpoint', () => {
    let response = '';
    service.getStatusViaHttp().subscribe((value) => (response = value));

    const request = http.expectOne('/api/shelly/rest/status');
    expect(request.request.responseType).toBe('text');
    request.flush('{"id":1,"result":{"output":true}}');

    expect(response).toContain('"output":true');
  });

  it('should read the WebSocket connection state', () => {
    service.getWebSocketConnection().subscribe();

    const request = http.expectOne('/api/shelly/ws/connection');
    expect(request.request.method).toBe('GET');
    request.flush({ connected: true, url: 'ws://shelly/rpc', lastError: null });
  });
});
