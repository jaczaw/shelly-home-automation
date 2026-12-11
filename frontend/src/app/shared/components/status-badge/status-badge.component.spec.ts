import { TestBed } from '@angular/core/testing';
import { StatusBadgeComponent } from './status-badge.component';

describe('StatusBadgeComponent', () => {
  it('should render a Polish label for a known status', async () => {
    await TestBed.configureTestingModule({
      imports: [StatusBadgeComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(StatusBadgeComponent);
    fixture.componentRef.setInput('status', 'COMPLETED');
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Zakończone');
  });

  it('should fall back to the raw status for an unknown value', async () => {
    await TestBed.configureTestingModule({
      imports: [StatusBadgeComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(StatusBadgeComponent);
    fixture.componentRef.setInput('status', 'CUSTOM');
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('CUSTOM');
  });
});
