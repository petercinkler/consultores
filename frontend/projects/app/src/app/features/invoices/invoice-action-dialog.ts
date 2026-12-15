import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface InvoiceActionData {
  kind: 'pay' | 'void';
  number: number;
  /** Earliest payment date (the issue date) and latest (today), as YYYY-MM-DD. */
  minDate: string;
  maxDate: string;
}

/** Asks for the payment date, or for the reason to void. Closes with that value. */
@Component({
  selector: 'app-invoice-action-dialog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>
      @if (data.kind === 'pay') {
        <ng-container i18n="@@invoice.payTitle"
          >Marcar la factura N.º {{ data.number }} como pagada</ng-container
        >
      } @else {
        <ng-container i18n="@@invoice.voidTitle"
          >Anular la factura N.º {{ data.number }}</ng-container
        >
      }
    </h2>
    <form [formGroup]="form" (ngSubmit)="submit()">
      <mat-dialog-content>
        @if (data.kind === 'pay') {
          <mat-form-field appearance="outline">
            <mat-label i18n="@@invoice.paidOn">Fecha de pago</mat-label>
            <input
              matInput
              type="date"
              formControlName="paidOn"
              [min]="data.minDate"
              [max]="data.maxDate"
              cdkFocusInitial
            />
            <mat-error i18n="@@invoice.paidOnError">Una fecha entre la emisión y hoy.</mat-error>
          </mat-form-field>
        } @else {
          <p i18n="@@invoice.voidExplain">
            Las horas de esta factura quedarán disponibles para otra. La anulación no se puede
            deshacer.
          </p>
          <mat-form-field appearance="outline" class="reason">
            <mat-label i18n="@@invoice.voidReason">Motivo</mat-label>
            <textarea
              matInput
              formControlName="reason"
              rows="3"
              maxlength="300"
              cdkFocusInitial
            ></textarea>
            <mat-error i18n="@@invoice.voidReasonRequired">Escribe el motivo.</mat-error>
          </mat-form-field>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close i18n="@@common.cancel">Cancelar</button>
        <button mat-flat-button type="submit" data-testid="confirm">
          @if (data.kind === 'pay') {
            <ng-container i18n="@@invoice.markPaid">Marcar como pagada</ng-container>
          } @else {
            <ng-container i18n="@@invoice.void">Anular</ng-container>
          }
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .reason {
      width: min(28rem, 100%);
    }
  `,
})
export class InvoiceActionDialog {
  protected readonly data = inject<InvoiceActionData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<InvoiceActionDialog, string>>(MatDialogRef);

  private readonly inRange = (c: { value: string }) =>
    c.value && (c.value < this.data.minDate || c.value > this.data.maxDate)
      ? { range: true }
      : null;

  protected readonly form = inject(NonNullableFormBuilder).group({
    paidOn: [
      this.data.maxDate,
      this.data.kind === 'pay' ? [Validators.required, this.inRange] : [],
    ],
    reason: ['', this.data.kind === 'void' ? [Validators.required, Validators.pattern(/\S/)] : []],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.ref.close(this.data.kind === 'pay' ? v.paidOn : v.reason.trim());
  }
}
