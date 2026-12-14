import { BooleanInput, coerceBooleanProperty } from '@angular/cdk/coercion';
import {
  AfterViewInit,
  booleanAttribute,
  Component,
  DoCheck,
  ElementRef,
  inject,
  Input,
  OnDestroy,
  OnInit,
  viewChild,
} from '@angular/core';
import {
  AbstractControl,
  ControlValueAccessor,
  FormGroupDirective,
  NgControl,
  NgForm,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { ErrorStateMatcher } from '@angular/material/core';
import { MatFormFieldControl } from '@angular/material/form-field';
import { Subject } from 'rxjs';
import { checkRut, cleanRut, formatPartialRut } from './rut';
import { rutValidator } from './rut.validator';

let nextId = 0;

/** At most 8 body digits plus the check digit. */
const MAX_SIGNIFICANT = 9;

/**
 * RUT input that formats while you type (`123456785` → `12.345.678-5`), keeps the caret in place,
 * accepts pasted RUTs in any common format, and validates the check digit by itself.
 *
 * The form value is the normalized RUT (`12345678-5`), or the partial text while it is incomplete.
 * Works inside `<mat-form-field>` like `matInput` (label, hint, errors, floating label).
 *
 * ```html
 * <mat-form-field>
 *   <mat-label>RUT</mat-label>
 *   <ngx-chile-rut formControlName="rut" />
 *   <mat-error>…</mat-error>
 * </mat-form-field>
 * ```
 */
@Component({
  selector: 'ngx-chile-rut',
  host: { class: 'ngx-chile-rut' },
  providers: [{ provide: MatFormFieldControl, useExisting: NgxChileRut }],
  template: `<input
    #input
    class="ngx-chile-rut-input"
    type="text"
    autocomplete="off"
    autocapitalize="characters"
    spellcheck="false"
    [id]="id"
    [placeholder]="placeholder"
    (input)="onInput()"
    (focus)="onFocus()"
    (blur)="onBlur()"
  />`,
  styles: `
    :host {
      display: block;
    }
    .ngx-chile-rut-input {
      width: 100%;
      padding: 0;
      margin: 0;
      border: none;
      outline: none;
      background: transparent;
      color: currentColor;
      font: inherit;
      letter-spacing: inherit;
    }
    .ngx-chile-rut-input::placeholder {
      color: var(--mat-form-field-container-text-placeholder-color, currentColor);
      opacity: 0.6;
    }
  `,
})
export class NgxChileRut
  implements
    ControlValueAccessor,
    MatFormFieldControl<string>,
    OnInit,
    AfterViewInit,
    DoCheck,
    OnDestroy
{
  readonly ngControl = inject(NgControl, { self: true, optional: true });
  private readonly parentForm = inject(NgForm, { optional: true });
  private readonly parentFormGroup = inject(FormGroupDirective, { optional: true });
  private readonly errorStateMatcher = inject(ErrorStateMatcher);
  private readonly inputRef = viewChild.required<ElementRef<HTMLInputElement>>('input');

  readonly stateChanges = new Subject<void>();
  readonly id = `ngx-chile-rut-${nextId++}`;
  readonly controlType = 'ngx-chile-rut';
  focused = false;
  errorState = false;

  private readonly validator: ValidatorFn = rutValidator();
  private currentValue: string | null = null;
  private pendingDisplay = '';
  private describedBy: string[] = [];
  private requiredInput: boolean | undefined;
  private disabledInput = false;
  private onChange: (value: string | null) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  constructor() {
    // Standard pattern for MatFormFieldControl: be the control's value accessor directly.
    if (this.ngControl) {
      this.ngControl.valueAccessor = this;
    }
  }

  @Input() placeholder = '';

  @Input({ transform: booleanAttribute })
  set required(value: boolean) {
    this.requiredInput = value;
    this.stateChanges.next();
  }
  get required(): boolean {
    return this.requiredInput ?? this.control?.hasValidator(Validators.required) ?? false;
  }

  @Input()
  set disabled(value: BooleanInput) {
    this.disabledInput = coerceBooleanProperty(value);
    this.applyDisabled();
  }
  get disabled(): boolean {
    return this.control?.disabled ?? this.disabledInput;
  }

  get value(): string | null {
    return this.currentValue;
  }

  get empty(): boolean {
    return !this.element?.value;
  }

  get shouldLabelFloat(): boolean {
    return this.focused || !this.empty;
  }

  private get control(): AbstractControl | null {
    return this.ngControl?.control ?? null;
  }

  private get element(): HTMLInputElement | undefined {
    try {
      return this.inputRef().nativeElement;
    } catch {
      return undefined; // view not created yet
    }
  }

  ngOnInit(): void {
    // RUT validation comes with the component; the form only adds `required` if it wants it.
    if (this.control && !this.control.hasValidator(this.validator)) {
      this.control.addValidators(this.validator);
      this.control.updateValueAndValidity({ emitEvent: false });
    }
  }

  ngAfterViewInit(): void {
    // Apply what arrived before the <input> existed (writeValue, describedby, disabled).
    const element = this.element!;
    element.value = this.pendingDisplay;
    element.required = this.required;
    this.setDescribedByIds(this.describedBy);
    this.applyDisabled();
  }

  ngDoCheck(): void {
    const parent = this.parentFormGroup ?? this.parentForm;
    const errorState = this.errorStateMatcher.isErrorState(this.control, parent);
    if (errorState !== this.errorState) {
      this.errorState = errorState;
      this.element?.setAttribute('aria-invalid', String(errorState));
      this.stateChanges.next();
    }
    if (this.element && this.element.required !== this.required) {
      this.element.required = this.required;
    }
  }

  ngOnDestroy(): void {
    this.control?.removeValidators(this.validator);
    this.stateChanges.complete();
  }

  // ControlValueAccessor

  writeValue(value: string | null): void {
    this.currentValue = value || null;
    const display = value ? this.displayOf(value) : '';
    this.pendingDisplay = display;
    if (this.element) {
      this.element.value = display;
    }
    this.stateChanges.next();
  }

  registerOnChange(fn: (value: string | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabledInput = isDisabled;
    this.applyDisabled();
  }

  // MatFormFieldControl

  setDescribedByIds(ids: string[]): void {
    this.describedBy = ids;
    const element = this.element;
    if (!element) {
      return;
    }
    if (ids.length) {
      element.setAttribute('aria-describedby', ids.join(' '));
    } else {
      element.removeAttribute('aria-describedby');
    }
  }

  onContainerClick(): void {
    if (!this.disabled) {
      this.element?.focus();
    }
  }

  // Events

  protected onInput(): void {
    const element = this.element!;
    const raw = element.value;
    const caret = element.selectionStart ?? raw.length;
    const significantBeforeCaret = cleanRut(raw.slice(0, caret)).length;

    const clean = cleanRut(raw).slice(0, MAX_SIGNIFICANT);
    const formatted = formatPartialRut(clean);
    element.value = formatted;
    const position = caretAfter(formatted, significantBeforeCaret);
    element.setSelectionRange(position, position);

    this.updateValue(clean);
  }

  protected onFocus(): void {
    this.focused = true;
    this.stateChanges.next();
  }

  protected onBlur(): void {
    this.focused = false;
    const result = checkRut(this.element?.value);
    if (result.valid && this.element) {
      this.element.value = result.formatted; // e.g. drops leading zeros
    }
    this.onTouched();
    this.stateChanges.next();
  }

  private updateValue(clean: string): void {
    let next: string | null;
    if (clean.length === 0) {
      next = null;
    } else if (clean.length === 1) {
      next = clean;
    } else {
      const candidate = `${clean.slice(0, -1)}-${clean.slice(-1)}`;
      const result = checkRut(candidate);
      next = result.valid ? result.normalized : candidate;
    }
    if (next !== this.currentValue) {
      this.currentValue = next;
      this.onChange(next);
      this.stateChanges.next();
    }
  }

  private displayOf(value: string): string {
    const result = checkRut(value);
    return result.valid ? result.formatted : formatPartialRut(cleanRut(value));
  }

  private applyDisabled(): void {
    if (this.element) {
      this.element.disabled = this.disabled;
    }
    this.stateChanges.next();
  }
}

/** Index in `formatted` just after the n-th digit or K. */
function caretAfter(formatted: string, significantCount: number): number {
  let seen = 0;
  let index = 0;
  while (index < formatted.length && seen < significantCount) {
    if (/[0-9K]/.test(formatted[index])) {
      seen++;
    }
    index++;
  }
  return index;
}
