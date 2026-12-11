import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.show(message, 'snackbar-success');
  }

  error(message: string): void {
    this.show(message, 'snackbar-error', 7000);
  }

  info(message: string): void {
    this.show(message, 'snackbar-info');
  }

  private show(message: string, panelClass: string, duration = 4500): void {
    this.snackBar.open(message, 'Zamknij', {
      duration,
      horizontalPosition: 'right',
      verticalPosition: 'bottom',
      panelClass: [panelClass],
    });
  }
}
