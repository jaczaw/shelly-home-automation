import { Injectable, signal } from '@angular/core';

export type ThemeMode = 'light' | 'dark' | 'system';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly storageKey = 'shelly-theme-mode';
  private readonly mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');

  readonly mode = signal<ThemeMode>(this.readMode());
  readonly isDark = signal(false);

  constructor() {
    this.apply();
    this.mediaQuery.addEventListener('change', () => {
      if (this.mode() === 'system') {
        this.apply();
      }
    });
  }

  setMode(mode: ThemeMode): void {
    this.mode.set(mode);
    localStorage.setItem(this.storageKey, mode);
    this.apply();
  }

  private readMode(): ThemeMode {
    const stored = localStorage.getItem(this.storageKey);
    return stored === 'light' || stored === 'dark' || stored === 'system' ? stored : 'system';
  }

  private apply(): void {
    const dark = this.mode() === 'dark' ||
      (this.mode() === 'system' && this.mediaQuery.matches);
    document.documentElement.classList.toggle('dark', dark);
    document.documentElement.classList.toggle('light', !dark);
    this.isDark.set(dark);
  }
}
