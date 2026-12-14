import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { NgxChileRut } from 'ngx-chile';
import { applyServerErrors } from '../../core/api/form-errors';
import { rutErrorText } from '../../shared/rut-errors';
import { AdminApi, Client } from './admin.api';

/** Create or edit a client. Closes with the saved client. */
@Component({
  selector: 'app-client-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    NgxChileRut,
  ],
  template: `
    <h2 mat-dialog-title>
      @if (client) {
        <ng-container i18n="@@client.edit">Editar cliente</ng-container>
      } @else {
        <ng-container i18n="@@client.new">Nuevo cliente</ng-container>
      }
    </h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content class="fields">
        <mat-form-field appearance="outline">
          <mat-label i18n="@@client.rut">RUT</mat-label>
          <ngx-chile-rut formControlName="rut" />
          <mat-error>{{ rutErrorText(form.controls.rut) }}</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@client.razonSocial">Razón social</mat-label>
          <input matInput formControlName="razonSocial" maxlength="200" />
          <mat-error i18n="@@common.required">Este campo es obligatorio.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@client.giro">Giro</mat-label>
          <input matInput formControlName="giro" maxlength="200" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@client.direccion">Dirección</mat-label>
          <input matInput formControlName="direccion" maxlength="200" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@client.comuna">Comuna</mat-label>
          <input matInput formControlName="comuna" maxlength="100" />
        </mat-form-field>
        <mat-checkbox formControlName="active" i18n="@@common.active">Activo</mat-checkbox>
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
  `,
})
export class ClientDialog {
  private readonly api = inject(AdminApi);
  private readonly ref = inject<MatDialogRef<ClientDialog, Client>>(MatDialogRef);
  protected readonly client = inject<Client | null>(MAT_DIALOG_DATA);
  protected readonly rutErrorText = rutErrorText;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    rut: [this.client?.rut ?? '', Validators.required],
    razonSocial: [this.client?.razonSocial ?? '', [Validators.required, Validators.maxLength(200)]],
    giro: [this.client?.giro ?? ''],
    direccion: [this.client?.direccion ?? ''],
    comuna: [this.client?.comuna ?? ''],
    active: [this.client?.active ?? true],
  });

  protected async save(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    try {
      const saved = await this.api.saveClient(this.client?.id ?? null, {
        ...this.form.getRawValue(),
        version: this.client?.version,
      });
      this.ref.close(saved);
    } catch (e) {
      this.error.set(applyServerErrors(this.form, e));
    } finally {
      this.saving.set(false);
    }
  }
}
