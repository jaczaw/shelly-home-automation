import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-status-badge',
  templateUrl: './status-badge.component.html',
  styleUrl: './status-badge.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();

  protected readonly label = computed(() => labelForStatus(this.status()));

  protected readonly toneClass = computed(() => {
    switch (this.status()) {
      case 'COMPLETED':
      case 'ONLINE':
      case 'ON':
        return 'bg-emerald-100 text-emerald-800';
      case 'PENDING':
        return 'bg-amber-100 text-amber-900';
      case 'ERROR':
      case 'PUBLISH_FAILED':
      case 'SEND_FAILED':
      case 'OFFLINE':
        return 'bg-red-100 text-red-800';
      case 'TIMEOUT':
        return 'bg-orange-100 text-orange-900';
      case 'OFF':
        return 'bg-slate-200 text-slate-700';
      default:
        return 'bg-slate-100 text-slate-700';
    }
  });
}

function labelForStatus(status: string): string {
  switch (status) {
    case 'COMPLETED':
      return 'Zakończone';
    case 'PENDING':
      return 'Oczekuje';
    case 'ERROR':
      return 'Błąd RPC';
    case 'TIMEOUT':
      return 'Timeout';
    case 'PUBLISH_FAILED':
      return 'Błąd publikacji';
    case 'SEND_FAILED':
      return 'Błąd wysyłki';
    case 'ONLINE':
      return 'Online';
    case 'OFFLINE':
      return 'Offline';
    case 'ON':
      return 'Włączony';
    case 'OFF':
      return 'Wyłączony';
    case 'UNKNOWN':
      return 'Nieznany';
    default:
      return status;
  }
}
