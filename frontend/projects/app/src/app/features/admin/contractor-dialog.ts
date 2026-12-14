import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { NgxChileRut } from 'ngx-chile';
import { DocumentType, RateCurrency, documentTypeLabel } from '../../core/api/document-type';
import { applyServerErrors } from '../../core/api/form-errors';
import { rutErrorText } from '../../shared/rut-errors';
import { Contractor } from '../profile/contractor.api';
import { AdminApi } from './admin.api';

/**
 * Create a contractor (login plus billing profile) or edit one. The e-mail and first password are
 * only asked when creating, so those controls are disabled when editing.
 */
@Component({
  selector: 'app-contractor-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    NgxChileRut,
  ],
  template: `
    <h2 mat-dialog-title>
      @if (contractor) {
        <ng-container i18n="@@contractor.edit">Editar consultor</ng-container>
      } @else {
        <ng-container i18n="@@contractor.new">Nuevo consultor</ng-container>
      }
    </h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content class="fields">
        <mat-form-field appearance="outline">
          <mat-label i18n="@@profile.name">Nombre</mat-label>
          <input matInput formControlName="displayName" maxlength="120" />
          <mat-error i18n="@@common.required">Este campo es obligatorio.</mat-error>
        </mat-form-field>
        @if (!contractor) {
          <mat-form-field appearance="outline">
            <mat-label i18n="@@profile.email">Correo</mat-label>
            <input matInput type="email" formControlName="email" autocomplete="off" />
            <mat-error>
              @if (form.controls.email.hasError('server')) {
                {{ form.controls.email.getError('server') }}
              } @else {
                <ng-container i18n="@@contractor.emailInvalid"
                  >Ingresa un correo válido.</ng-container
                >
              }
            </mat-error>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label i18n="@@contractor.password">Contraseña inicial</mat-label>
            <input
              matInput
              type="text"
              formControlName="initialPassword"
              autocomplete="new-password"
            />
            <mat-hint i18n="@@contractor.passwordHint"
              >Mínimo 8 caracteres. Compártela por un canal seguro.</mat-hint
            >
            <mat-error i18n="@@contractor.passwordShort">Mínimo 8 caracteres.</mat-error>
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label i18n="@@client.rut">RUT</mat-label>
          <ngx-chile-rut formControlName="rut" />
          <mat-error>{{ rutErrorText(form.controls.rut) }}</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@profile.documentType">Documento que emites</mat-label>
          <mat-select formControlName="documentType">
            @for (type of documentTypes; track type) {
              <mat-option [value]="type">{{ documentTypeLabel(type) }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <div class="rate">
          <mat-form-field appearance="outline">
            <mat-label i18n="@@contractor.currency">Moneda</mat-label>
            <mat-select formControlName="rateCurrency">
              <mat-option value="CLP">CLP</mat-option>
              <mat-option value="UF">UF</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label i18n="@@profile.rate">Tarifa por hora</mat-label>
            <input
              matInput
              type="number"
              min="0"
              [step]="form.controls.rateCurrency.value === 'UF' ? 0.0001 : 1"
              formControlName="hourlyRate"
            />
            <mat-error i18n="@@contractor.rateInvalid">Ingresa una tarifa válida.</mat-error>
          </mat-form-field>
        </div>
        @if (contractor) {
          <mat-checkbox formControlName="enabled" i18n="@@contractor.enabled"
            >Puede iniciar sesión</mat-checkbox
          >
        }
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
    .rate {
      display: grid;
      grid-template-columns: 8rem 1fr;
      gap: 0.75rem;
    }
  `,
})
export class ContractorDialog {
  private readonly api = inject(AdminApi);
  private readonly ref = inject<MatDialogRef<ContractorDialog, Contractor>>(MatDialogRef);
  protected readonly contractor = inject<Contractor | null>(MAT_DIALOG_DATA);
  protected readonly documentTypes: DocumentType[] = ['FACTURA', 'BOLETA_HONORARIOS'];
  protected readonly documentTypeLabel = documentTypeLabel;
  protected readonly rutErrorText = rutErrorText;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    displayName: [
      this.contractor?.displayName ?? '',
      [Validators.required, Validators.maxLength(120)],
    ],
    email: [{ value: '', disabled: !!this.contractor }, [Validators.required, Validators.email]],
    initialPassword: [
      { value: '', disabled: !!this.contractor },
      [Validators.required, Validators.minLength(8)],
    ],
    rut: [this.contractor?.rut ?? '', Validators.required],
    documentType: [this.contractor?.documentType ?? ('FACTURA' as DocumentType)],
    rateCurrency: [this.contractor?.rateCurrency ?? ('CLP' as RateCurrency)],
    hourlyRate: [this.contractor?.hourlyRate ?? 0, [Validators.required, Validators.min(0)]],
    enabled: [this.contractor?.enabled ?? true],
  });

  protected async save(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    const terms = {
      displayName: v.displayName,
      rut: v.rut,
      documentType: v.documentType,
      rateCurrency: v.rateCurrency,
      hourlyRate: v.hourlyRate,
    };
    try {
      const saved = this.contractor
        ? await this.api.updateContractor(this.contractor.id, {
            ...terms,
            enabled: v.enabled,
            version: this.contractor.version,
          })
        : await this.api.createContractor({
            ...terms,
            email: v.email,
            initialPassword: v.initialPassword,
          });
      this.ref.close(saved);
    } catch (e) {
      this.error.set(applyServerErrors(this.form, e));
    } finally {
      this.saving.set(false);
    }
  }
}
