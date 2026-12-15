import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { applyServerErrors } from '../../core/api/form-errors';
import { AdminApi, TaxKind, TaxRate } from './admin.api';
import { taxKindLabel } from './tax-labels';

const endAfterStart = (group: AbstractControl): ValidationErrors | null => {
  const { validFrom, validTo } = group.value as { validFrom?: string; validTo?: string };
  return validFrom && validTo && validTo <= validFrom ? { periodOrder: true } : null;
};

/** "Agregar tasa". The server refuses overlapping periods; an open rate is ended automatically. */
@Component({
  selector: 'app-tax-rate-dialog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title i18n="@@tax.add">Agregar tasa</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content class="fields">
        <mat-form-field appearance="outline">
          <mat-label i18n="@@tax.kind">Impuesto</mat-label>
          <mat-select formControlName="kind">
            @for (k of kinds; track k) {
              <mat-option [value]="k">{{ kindLabel(k) }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@tax.rate">Tasa (%)</mat-label>
          <input matInput type="number" formControlName="rate" min="0" max="99.99" step="0.01" />
          <mat-error i18n="@@tax.rateError"
            >Un porcentaje entre 0 y 99,99, con hasta dos decimales.</mat-error
          >
        </mat-form-field>
        <div class="row">
          <mat-form-field appearance="outline">
            <mat-label i18n="@@tax.validFrom">Vigente desde</mat-label>
            <input matInput type="date" formControlName="validFrom" />
            <mat-error i18n="@@common.required">Este campo es obligatorio.</mat-error>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label i18n="@@tax.validTo">Hasta (sin incluir)</mat-label>
            <input matInput type="date" formControlName="validTo" />
            <mat-hint i18n="@@tax.validToHint">Vacío: sin fecha de término.</mat-hint>
          </mat-form-field>
        </div>
        @if (form.hasError('periodOrder')) {
          <p class="error-text" role="alert" i18n="@@problem.ratePeriodInvalid">
            La fecha de término debe ser posterior a la de inicio.
          </p>
        }
        <mat-form-field appearance="outline">
          <mat-label i18n="@@tax.legalBasis">Base legal</mat-label>
          <input matInput formControlName="legalBasis" maxlength="200" />
        </mat-form-field>
        <p class="muted" i18n="@@tax.openHint">
          Si hay una tasa del mismo impuesto sin fecha de término, termina el día en que empieza la
          nueva.
        </p>
        @if (error(); as error) {
          <p class="error-text" role="alert">{{ error }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close i18n="@@common.cancel">Cancelar</button>
        <button mat-flat-button type="submit" [disabled]="saving()" i18n="@@common.save">
          Guardar
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .fields {
      display: grid;
      gap: 0.25rem;
    }
    .row {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
    }
  `,
})
export class TaxRateDialog {
  private readonly api = inject(AdminApi);
  private readonly ref = inject<MatDialogRef<TaxRateDialog, TaxRate>>(MatDialogRef);
  protected readonly kinds: TaxKind[] = ['IVA', 'RETENCION_HONORARIOS'];
  protected readonly kindLabel = taxKindLabel;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      kind: ['RETENCION_HONORARIOS' as TaxKind],
      rate: [
        null as number | null,
        [
          Validators.required,
          Validators.min(0),
          Validators.max(99.99),
          Validators.pattern(/^\d{1,2}(\.\d{1,2})?$/),
        ],
      ],
      validFrom: ['', Validators.required],
      validTo: [''],
      legalBasis: [''],
    },
    { validators: endAfterStart },
  );

  protected async save(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    try {
      const saved = await this.api.createTaxRate({
        kind: v.kind,
        rate: Number(v.rate),
        validFrom: v.validFrom,
        validTo: v.validTo || null,
        legalBasis: v.legalBasis.trim() || null,
      });
      this.ref.close(saved);
    } catch (e) {
      this.error.set(applyServerErrors(this.form, e));
    } finally {
      this.saving.set(false);
    }
  }
}
