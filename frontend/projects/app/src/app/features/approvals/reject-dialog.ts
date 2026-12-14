import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface RejectDialogData {
  contractorName: string;
  projectName: string;
}

/** Asks for the reason. Returns the comment, or undefined when cancelled. */
@Component({
  selector: 'app-reject-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title i18n="@@reject.title">Rechazar semana</h2>
    <form [formGroup]="form" (ngSubmit)="confirm()">
      <mat-dialog-content>
        <p i18n="@@reject.body">
          {{ data.contractorName }} verá tu comentario sobre {{ data.projectName }} y podrá corregir
          sus horas.
        </p>
        <mat-form-field appearance="outline" class="full">
          <mat-label i18n="@@reject.comment">Motivo del rechazo</mat-label>
          <textarea
            matInput
            formControlName="comment"
            rows="4"
            maxlength="500"
            cdkFocusInitial
          ></textarea>
          <mat-hint align="end">{{ form.controls.comment.value.length }}/500</mat-hint>
          @if (form.controls.comment.hasError('required')) {
            <mat-error i18n="@@reject.required">Escribe un comentario.</mat-error>
          }
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close i18n="@@common.cancel">Cancelar</button>
        <button mat-flat-button type="submit" class="danger" i18n="@@reject.confirm">
          Rechazar
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .full {
      width: 100%;
    }
    .danger {
      --mat-button-filled-container-color: var(--mat-sys-error);
      --mat-button-filled-label-text-color: var(--mat-sys-on-error);
    }
  `,
})
export class RejectDialog {
  protected readonly data = inject<RejectDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<RejectDialog, string>>(MatDialogRef);

  protected readonly form = inject(NonNullableFormBuilder).group({
    comment: ['', [Validators.required, Validators.maxLength(500), Validators.pattern(/\S/)]],
  });

  protected confirm(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.ref.close(this.form.controls.comment.value.trim());
  }
}
