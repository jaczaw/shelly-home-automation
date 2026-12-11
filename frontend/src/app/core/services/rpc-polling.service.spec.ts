import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiError, RpcExchange, RpcExchangeStatus } from '../models/shelly.models';
import { RpcPollingService } from './rpc-polling.service';
import { ShellyApiService } from './shelly-api.service';

describe('RpcPollingService', () => {
  let api: jasmine.SpyObj<Pick<ShellyApiService, 'getRpcExchange'>>;
  let service: RpcPollingService;

  beforeEach(() => {
    api = jasmine.createSpyObj<Pick<ShellyApiService, 'getRpcExchange'>>(
      'ShellyApiService',
      ['getRpcExchange'],
    );
    TestBed.configureTestingModule({
      providers: [RpcPollingService, { provide: ShellyApiService, useValue: api }],
    });
    service = TestBed.inject(RpcPollingService);
  });

  it('should emit the first terminal status', fakeAsync(() => {
    api.getRpcExchange.and.returnValues(
      of(exchange('PENDING')),
      of(exchange('COMPLETED')),
    );

    let result: RpcExchange | undefined;
    service.watch(42).subscribe((value) => (result = value));

    tick(0);
    tick(750);

    expect(result?.status).toBe('COMPLETED');
  }));

  it('should fail with a 504 error when only PENDING statuses arrive', fakeAsync(() => {
    api.getRpcExchange.and.returnValue(of(exchange('PENDING')));

    let error: unknown;
    service.watch(42, 1000).subscribe({ error: (value) => (error = value) });

    tick(1000);

    expect(error instanceof ApiError).toBeTrue();
    expect((error as ApiError).status).toBe(504);
  }));
});

function exchange(status: RpcExchangeStatus): RpcExchange {
  return {
    requestId: 42,
    transport: 'MQTT',
    deviceId: 'shelly1mini-test',
    method: 'Switch.Set',
    requestPayload: '{}',
    responsePayload: status === 'COMPLETED' ? '{"ok":true}' : null,
    status,
    errorMessage: null,
    requestedAt: '2026-12-11T10:00:00Z',
    completedAt: status === 'PENDING' ? null : '2026-12-11T10:00:01Z',
  };
}
