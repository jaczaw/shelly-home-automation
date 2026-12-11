import { TestBed } from '@angular/core/testing';
import { ThemeService } from './theme.service';

describe('ThemeService', () => {
  beforeEach(() => {
    localStorage.removeItem('shelly-theme-mode');
    document.documentElement.classList.remove('dark');
    TestBed.configureTestingModule({ providers: [ThemeService] });
  });

  it('should persist and apply the dark mode', () => {
    const service = TestBed.inject(ThemeService);

    service.setMode('dark');

    expect(service.mode()).toBe('dark');
    expect(service.isDark()).toBeTrue();
    expect(localStorage.getItem('shelly-theme-mode')).toBe('dark');
    expect(document.documentElement.classList.contains('dark')).toBeTrue();
  });

  it('should apply the light mode after switching from dark', () => {
    const service = TestBed.inject(ThemeService);
    service.setMode('dark');

    service.setMode('light');

    expect(service.mode()).toBe('light');
    expect(service.isDark()).toBeFalse();
    expect(document.documentElement.classList.contains('dark')).toBeFalse();
  });
});
