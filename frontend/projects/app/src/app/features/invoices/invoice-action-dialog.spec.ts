import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { InvoiceActionData, InvoiceActionDialog } from './invoice-action-dialog';

function open(data: InvoiceActionData) {
  const close = vi.fn();
  TestBed.configureTestingModule({
    imports: [InvoiceActionDialog],
    providers: [
      { provide: MAT_DIALOG_DATA, useValue: data },
      { provide: MatDialogRef, useValue: { close } },
    ],
  });
  const fixture = TestBed.createComponent(InvoiceActionDialog);
  const el = fixture.nativeElement as HTMLElement;
  const submit = () => el.querySelector('form')!.dispatchEvent(new Event('submit'));
  return { fixture, el, close, submit };
}

describe('InvoiceActionDialog', () => {
  it('pays today by default and refuses a date before the issue date', async () => {
    const { fixture, el, close, submit } = open({
      kind: 'pay',
      number: 1001,
      minDate: '2026-12-01',
      maxDate: '2026-12-15',
    });
    await fixture.whenStable();
    const input = el.querySelector('input')!;
    input.value = '2026-11-30';
    input.dispatchEvent(new Event('input'));
    submit();
    expect(close).not.toHaveBeenCalled();

    input.value = '2026-12-10';
    input.dispatchEvent(new Event('input'));
    submit();
    expect(close).toHaveBeenCalledWith('2026-12-10');
  });

  it('needs a reason to void, and returns it trimmed', async () => {
    const { fixture, el, close, submit } = open({
      kind: 'void',
      number: 1001,
      minDate: '2026-12-01',
      maxDate: '2026-12-15',
    });
    await fixture.whenStable();
    submit();
    expect(close).not.toHaveBeenCalled();

    const textarea = el.querySelector('textarea')!;
    textarea.value = '  Rechazada por el SII  ';
    textarea.dispatchEvent(new Event('input'));
    submit();
    expect(close).toHaveBeenCalledWith('Rechazada por el SII');
  });
});
