import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import {
  Component,
  DestroyRef,
  LOCALE_ID,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormArray,
  FormControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatRadioModule } from '@angular/material/radio';
import { MatSelectModule } from '@angular/material/select';
import { StepperSelectionEvent } from '@angular/cdk/stepper';
import { MatStepperModule } from '@angular/material/stepper';
import { CanDeactivateFn, Router, RouterLink } from '@angular/router';
import { ClpPipe, RutPipe, UfPipe, formatClp, formatUf } from 'ngx-chile';
import { debounceTime, map, startWith } from 'rxjs';
import { DocumentType, RateCurrency, documentTypeLabel } from '../../core/api/document-type';
import { problemMessage } from '../../core/api/problem-message';
import { displayDate, todayIso } from '../../core/time/week';
import { InvoiceTotals } from './invoice-totals';
import {
  BillableGroup,
  ClientOption,
  Draft,
  InvoicesApi,
  OverlappingInvoice,
  Preview,
} from './invoices.api';
import { convertRate, defaultDescription, isQuarterHours, lineAmount } from './invoice-math';

/**
 * `sessionStorage` key of the unsaved draft, so a page reload doesn't lose it.
 * It lasts for the browser tab only, and is cleared when the invoice is issued or discarded.
 */
export const DRAFT_KEY = 'consultores.invoice-draft';

type LineForm = FormGroup<{
  include: FormControl<boolean>;
  description: FormControl<string>;
  hours: FormControl<number>;
  rate: FormControl<number>;
}>;

interface StoredDraft {
  client: { clientId: number | null; periodFrom: string; periodTo: string };
  document: { documentType: DocumentType; currency: RateCurrency; ufDate: string };
  /** The billable hours the lines were built from, and the key they were loaded for. */
  groups: BillableGroup[];
  groupsKey: string;
  /** `rateEdited`: typed by hand, so a change of UF value leaves it alone. */
  lines: {
    include: boolean;
    description: string;
    hours: number;
    rate: number;
    rateEdited: boolean;
  }[];
}

/** The period must start on or before its last day. */
const periodOrder: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const { periodFrom, periodTo } = group.value as { periodFrom?: string; periodTo?: string };
  return periodFrom && periodTo && periodFrom > periodTo ? { periodOrder: true } : null;
};

/** A UF invoice needs the date whose UF value converts it to pesos. */
const ufDateWhenUf: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const { currency, ufDate } = group.value as { currency?: RateCurrency; ufDate?: string };
  return currency === 'UF' && !ufDate ? { ufDateRequired: true } : null;
};

const quarterHours: ValidatorFn = (c: AbstractControl): ValidationErrors | null =>
  c.value == null || c.value === '' || isQuarterHours(Number(c.value)) ? null : { quarter: true };

const atLeastOneLine: ValidatorFn = (array: AbstractControl): ValidationErrors | null =>
  (array as FormArray<LineForm>).controls.some((l) => l.controls.include.value)
    ? null
    : { noLines: true };

/** First day of last month: the usual period to bill. */
function defaultFrom(today: string): string {
  const [y, m] = today.split('-').map(Number);
  const prev = m === 1 ? [y - 1, 12] : [y, m - 1];
  return `${prev[0]}-${String(prev[1]).padStart(2, '0')}-01`;
}

/**
 * Nueva factura, in four steps: client and period, document, hours, review. The browser only
 * previews amounts; the review step shows the server's calculation, which is what gets issued.
 */
@Component({
  selector: 'app-invoice-wizard',
  imports: [
    DatePipe,
    DecimalPipe,
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatRadioModule,
    MatSelectModule,
    MatStepperModule,
    ClpPipe,
    RutPipe,
    UfPipe,
    InvoiceTotals,
  ],
  templateUrl: './invoice-wizard.html',
  styleUrl: './invoice-wizard.scss',
})
export class InvoiceWizard {
  private readonly api = inject(InvoicesApi);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly locale = inject(LOCALE_ID);

  protected readonly displayDate = displayDate;
  protected readonly typeLabel = documentTypeLabel;
  protected readonly today = todayIso();

  readonly form = this.fb.group({
    client: this.fb.group(
      {
        clientId: this.fb.control<number | null>(null, Validators.required),
        periodFrom: [defaultFrom(this.today), Validators.required],
        periodTo: [this.today, Validators.required],
      },
      { validators: periodOrder },
    ),
    document: this.fb.group(
      {
        documentType: this.fb.control<DocumentType>('FACTURA'),
        currency: this.fb.control<RateCurrency>('CLP'),
        ufDate: [this.today],
      },
      { validators: ufDateWhenUf },
    ),
    lines: this.fb.array<LineForm>([], atLeastOneLine),
  });

  protected readonly clients = signal<ClientOption[]>([]);
  protected readonly groups = signal<BillableGroup[]>([]);
  private groupsKey = '';
  protected readonly loadingLines = signal(false);
  protected readonly linesError = signal<string | null>(null);
  protected readonly overlapping = signal<OverlappingInvoice[]>([]);
  protected readonly preview = signal<Preview | null>(null);
  protected readonly previewing = signal(false);
  protected readonly previewError = signal<string | null>(null);
  protected readonly issuing = signal(false);
  private issued = false;

  private readonly clientValue = toSignal(
    this.form.controls.client.valueChanges.pipe(
      startWith(null),
      map(() => this.form.controls.client.getRawValue()),
    ),
    { requireSync: true },
  );
  private readonly documentValue = toSignal(
    this.form.controls.document.valueChanges.pipe(
      startWith(null),
      map(() => this.form.controls.document.getRawValue()),
    ),
    { requireSync: true },
  );
  protected readonly linesValue = toSignal(
    this.form.controls.lines.valueChanges.pipe(
      startWith(null),
      map(() => this.form.controls.lines.getRawValue()),
    ),
    { requireSync: true },
  );

  protected readonly selectedClient = computed(() =>
    this.clients().find((c) => c.id === this.clientValue().clientId),
  );
  protected readonly currency = computed(() => this.documentValue().currency);

  /**
   * The UF value used to convert rates between CLP and UF: the invoice's UF date for a UF invoice,
   * today otherwise (a CLP invoice can still bill a contractor whose rate is agreed in UF).
   */
  protected readonly ufDate = computed(() => {
    const d = this.documentValue();
    return d.currency === 'UF' ? d.ufDate : this.today;
  });
  protected readonly uf = httpResource<{ date: string; value: number }>(() =>
    this.ufDate() ? `/api/v1/uf/${this.ufDate()}` : undefined,
  );
  private readonly ufValue = computed(() => (this.uf.hasValue() ? this.uf.value().value : null));
  protected readonly needsUf = computed(
    () => this.currency() === 'UF' || this.groups().some((g) => g.rateCurrency !== this.currency()),
  );

  /** The browser's estimate per line and in total, in the invoice currency. */
  protected readonly amounts = computed(() =>
    this.linesValue().map((l) =>
      l.include && l.hours > 0 && l.rate >= 0 ? lineAmount(l.hours, l.rate, this.currency()) : 0,
    ),
  );
  protected readonly estimate = computed(() => this.amounts().reduce((a, b) => a + b, 0));

  constructor() {
    this.api.clients().then(
      (c) => this.clients.set(c),
      (e: unknown) => this.linesError.set(problemMessage(e)),
    );
    this.restore();

    const destroyRef = inject(DestroyRef);
    this.form.valueChanges
      .pipe(debounceTime(300), takeUntilDestroyed(destroyRef))
      .subscribe(() => this.store());

    // The debounce above can lose the last edit when the page goes away at once (F5 right after
    // typing), so also save on the way out.
    const saveNow = () => this.store();
    window.addEventListener('pagehide', saveNow);
    destroyRef.onDestroy(() => window.removeEventListener('pagehide', saveNow));

    // Warn, without blocking, when the period overlaps an invoice already issued for the client.
    this.form.controls.client.valueChanges
      .pipe(debounceTime(400), takeUntilDestroyed(destroyRef))
      .subscribe(() => void this.checkOverlap());
    void this.checkOverlap();

    // Rates nobody typed follow the currency and the UF value as they change or arrive.
    effect(() => {
      this.currency();
      this.ufValue();
      untracked(() => this.reconvertPristineRates());
    });
  }

  /** The unsaved-changes guard asks before leaving a wizard with work in it. */
  canLeave(): boolean {
    return this.issued || this.form.pristine;
  }

  protected onStep(event: StepperSelectionEvent): void {
    this.store();
    if (event.selectedIndex === 2) {
      void this.loadLines();
    }
    if (event.selectedIndex === 3) {
      void this.runPreview();
    }
  }

  protected get lines(): FormArray<LineForm> {
    return this.form.controls.lines;
  }

  protected group(index: number): BillableGroup {
    return this.groups()[index];
  }

  /** Builds the lines from the period's billable hours, unless they are already loaded for it. */
  protected async loadLines(force = false): Promise<void> {
    const c = this.form.controls.client.getRawValue();
    if (!c.clientId) {
      return;
    }
    const key = `${c.clientId}|${c.periodFrom}|${c.periodTo}`;
    if (key === this.groupsKey && !force) {
      return;
    }
    this.loadingLines.set(true);
    this.linesError.set(null);
    try {
      const groups = await this.api.billable(c.clientId, c.periodFrom, c.periodTo);
      this.groupsKey = key;
      this.setLines(groups, null);
    } catch (e) {
      this.linesError.set(problemMessage(e));
    } finally {
      this.loadingLines.set(false);
    }
  }

  protected toggle(index: number): void {
    const line = this.lines.at(index);
    const include = line.controls.include.value;
    for (const name of ['description', 'hours', 'rate'] as const) {
      if (include) {
        line.controls[name].enable({ emitEvent: false });
      } else {
        line.controls[name].disable({ emitEvent: false });
      }
    }
    this.lines.updateValueAndValidity();
  }

  protected async issue(): Promise<void> {
    const draft = this.draft();
    if (!draft) {
      return;
    }
    this.issuing.set(true);
    this.previewError.set(null);
    try {
      const invoice = await this.api.issue(draft);
      this.issued = true;
      sessionStorage.removeItem(DRAFT_KEY);
      await this.router.navigate(['/invoices', invoice.id]);
    } catch (e) {
      this.previewError.set(problemMessage(e));
    } finally {
      this.issuing.set(false);
    }
  }

  protected discard(): void {
    sessionStorage.removeItem(DRAFT_KEY);
    this.issued = true; // nothing left to lose
    void this.router.navigate(['/invoices']);
  }

  /** The contractor's own rate, as agreed: `UF 0,9000` or `$35.000`. */
  protected agreedRate(g: BillableGroup): string {
    return g.rateCurrency === 'UF'
      ? formatUf(g.rate, this.locale, 4)
      : formatClp(g.rate, this.locale);
  }

  protected rateLabel(): string {
    return this.currency() === 'UF'
      ? $localize`:@@wizard.rateUf:Tarifa por hora (UF)`
      : $localize`:@@wizard.rateClp:Tarifa por hora ($)`;
  }

  private async runPreview(): Promise<void> {
    const draft = this.draft();
    this.preview.set(null);
    if (!draft) {
      return;
    }
    this.previewing.set(true);
    this.previewError.set(null);
    try {
      this.preview.set(await this.api.preview(draft));
    } catch (e) {
      this.previewError.set(problemMessage(e));
    } finally {
      this.previewing.set(false);
    }
  }

  private draft(): Draft | null {
    const c = this.form.controls.client.getRawValue();
    const d = this.form.controls.document.getRawValue();
    if (!c.clientId || this.form.invalid) {
      return null;
    }
    const lines = this.lines.getRawValue().flatMap((l, i) => {
      const g = this.groups()[i];
      return l.include
        ? [
            {
              projectId: g.projectId,
              contractorId: g.contractorId,
              description: l.description.trim(),
              hours: Number(l.hours),
              rate: Number(l.rate),
            },
          ]
        : [];
    });
    return {
      clientId: c.clientId,
      periodFrom: c.periodFrom,
      periodTo: c.periodTo,
      documentType: d.documentType,
      currency: d.currency,
      ufDate: d.currency === 'UF' ? d.ufDate : null,
      lines,
    };
  }

  private async checkOverlap(): Promise<void> {
    const c = this.form.controls.client.getRawValue();
    if (!c.clientId || !c.periodFrom || !c.periodTo || c.periodFrom > c.periodTo) {
      this.overlapping.set([]);
      return;
    }
    try {
      this.overlapping.set(await this.api.overlapping(c.clientId, c.periodFrom, c.periodTo));
    } catch {
      this.overlapping.set([]);
    }
  }

  private setLines(groups: BillableGroup[], stored: StoredDraft['lines'] | null): void {
    this.groups.set(groups);
    this.lines.clear({ emitEvent: false });
    groups.forEach((g, i) => {
      const s = stored?.[i];
      const line: LineForm = this.fb.group({
        include: [s?.include ?? true],
        description: [
          s?.description ??
            defaultDescription(g.projectName, g.contractorName, g.firstDate, g.lastDate),
          [Validators.required, Validators.maxLength(300)],
        ],
        hours: [
          s?.hours ?? g.hours,
          [Validators.required, Validators.min(0.25), Validators.max(g.hours), quarterHours],
        ],
        rate: [s?.rate ?? this.defaultRate(g) ?? 0, [Validators.required, Validators.min(0)]],
      });
      if (s?.rateEdited) {
        line.controls.rate.markAsDirty();
      }
      this.lines.push(line, { emitEvent: false });
      if (s && !s.include) {
        this.toggle(i);
      }
    });
    this.lines.updateValueAndValidity();
  }

  /** After a change of currency or UF date, rates nobody typed follow the new conversion. */
  private reconvertPristineRates(): void {
    this.lines.controls.forEach((line, i) => {
      const rate = line.controls.rate;
      const converted = this.defaultRate(this.groups()[i]);
      if (rate.pristine && converted != null && rate.value !== converted) {
        rate.setValue(converted);
      }
    });
  }

  private defaultRate(g: BillableGroup): number | null {
    return convertRate(g.rate, g.rateCurrency, this.currency(), this.ufValue());
  }

  private store(): void {
    if (this.issued) {
      return;
    }
    const value: StoredDraft = {
      client: this.form.controls.client.getRawValue(),
      document: this.form.controls.document.getRawValue(),
      groups: this.groups(),
      groupsKey: this.groupsKey,
      lines: this.lines.controls.map((l) => ({
        ...l.getRawValue(),
        rateEdited: l.controls.rate.dirty,
      })),
    };
    sessionStorage.setItem(DRAFT_KEY, JSON.stringify(value));
  }

  private restore(): void {
    const raw = sessionStorage.getItem(DRAFT_KEY);
    if (!raw) {
      return;
    }
    try {
      const stored = JSON.parse(raw) as StoredDraft;
      // With events: the currency and UF signals must see the restored values before the lines
      // are rebuilt, or untyped rates would be converted for the wrong currency.
      this.form.controls.client.setValue(stored.client);
      this.form.controls.document.setValue(stored.document);
      this.groupsKey = stored.groupsKey;
      this.setLines(stored.groups, stored.lines);
      this.form.markAsDirty();
    } catch {
      sessionStorage.removeItem(DRAFT_KEY);
    }
  }

  /** Shown in step 1: how the chosen period reads. */
  protected periodDays(): number {
    const c = this.clientValue();
    if (!c.periodFrom || !c.periodTo || c.periodFrom > c.periodTo) {
      return 0;
    }
    return Math.round((Date.parse(c.periodTo) - Date.parse(c.periodFrom)) / 86_400_000) + 1;
  }
}

/** Leaving with unsaved work asks first. The draft also survives a reload. */
export const unsavedInvoiceGuard: CanDeactivateFn<InvoiceWizard> = (wizard) =>
  wizard.canLeave() ||
  window.confirm(
    $localize`:@@wizard.leave:Hay una factura sin emitir. El borrador se guarda en esta pestaña. ¿Salir de todos modos?`,
  );
