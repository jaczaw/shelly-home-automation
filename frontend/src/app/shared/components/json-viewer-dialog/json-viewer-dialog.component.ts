import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';

export interface JsonViewerDialogData {
  title: string;
  payload: string;
}

@Component({
  selector: 'app-json-viewer-dialog',
  imports: [MatDialogModule, MatButtonModule],
  templateUrl: './json-viewer-dialog.component.html',
  styleUrl: './json-viewer-dialog.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class JsonViewerDialogComponent {
  protected readonly data = inject<JsonViewerDialogData>(MAT_DIALOG_DATA);
}
