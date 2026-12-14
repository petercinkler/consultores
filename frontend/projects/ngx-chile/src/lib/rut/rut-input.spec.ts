import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { NgxChileRut } from './rut-input';

@Component({
  imports: [ReactiveFormsModule, MatFormFieldModule, NgxChileRut],
  template: `
    <form [formGroup]="form">
      <mat-form-field>
        <mat-label>RUT</mat-label>
        <ngx-chile-rut formControlName="rut" />
        <mat-hint>12.345.678-5</mat-hint>
        @if (form.controls.rut.hasError('rutCheckDigit')) {
          <mat-error>check digit</mat-error>
        }
        @if (form.controls.rut.hasError('required')) {
          <mat-error>required</mat-error>
        }
      </mat-form-field>
    </form>
  `,
})
class Host {
  readonly form = new FormGroup({
    rut: new FormControl<string | null>(null, Validators.required),
  });
}

describe('NgxChileRut', () => {
  let fixture: ComponentFixture<Host>;
  let host: Host;

  const input = () => (fixture.nativeElement as HTMLElement).querySelector('input')!;
  const control = () => host.form.controls.rut;

  /** Simulates typing or pasting: the browser sets the value and caret, then fires `input`. */
  async function type(value: string, caret = value.length) {
    const el = input();
    el.value = value;
    el.setSelectionRange(caret, caret);
    el.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  beforeEach(async () => {
    fixture = TestBed.createComponent(Host);
    host = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('formats while typing and emits the normalized RUT', async () => {
    await type('123456785');
    expect(input().value).toBe('12.345.678-5');
    expect(control().value).toBe('12345678-5');
    expect(control().valid).toBe(true);
  });

  it('accepts a pasted RUT in any common format', async () => {
    await type('  12.345.678 - 5 ');
    expect(input().value).toBe('12.345.678-5');
    expect(control().value).toBe('12345678-5');
  });

  it('validates the check digit without extra configuration', async () => {
    await type('12.345.678-0');
    expect(control().errors).toEqual({ rutCheckDigit: true });
  });

  it('keeps the caret after the digit just typed', async () => {
    await type('1234');
    expect(input().value).toBe('123-4');
    expect(input().selectionStart).toBe(5);

    // Insert "9" after "12" in "123-4" → "1293-4"… formatted as "1.293-4", caret after the 9.
    await type('1293-4', 3);
    expect(input().value).toBe('1.293-4');
    expect(input().selectionStart).toBe(4);
  });

  it('shows a value written by the form, formatted', async () => {
    control().setValue('12345678-5');
    await fixture.whenStable();
    expect(input().value).toBe('12.345.678-5');
  });

  it('is labelled by the form field and described by its hint', async () => {
    const label = (fixture.nativeElement as HTMLElement).querySelector('label')!;
    expect(label.getAttribute('for')).toBe(input().id);
    const hintId = (fixture.nativeElement as HTMLElement).querySelector('mat-hint')!.id;
    expect(input().getAttribute('aria-describedby')).toContain(hintId);
    expect(input().required).toBe(true);
  });

  it('marks itself invalid for assistive tech once touched', async () => {
    input().dispatchEvent(new Event('focus'));
    input().dispatchEvent(new Event('blur'));
    await fixture.whenStable();
    expect(control().touched).toBe(true);
    expect(input().getAttribute('aria-invalid')).toBe('true');
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('mat-error')?.textContent,
    ).toContain('required');
  });

  it('follows the disabled state of the form control', async () => {
    control().disable();
    await fixture.whenStable();
    expect(input().disabled).toBe(true);
  });
});
