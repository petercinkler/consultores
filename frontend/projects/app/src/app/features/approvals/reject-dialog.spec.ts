import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { RejectDialog } from './reject-dialog';

describe('RejectDialog', () => {
  it('needs a comment, and returns it trimmed', async () => {
    const close = vi.fn();
    TestBed.configureTestingModule({
      imports: [RejectDialog],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: { contractorName: 'María', projectName: 'Core' } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    const fixture = TestBed.createComponent(RejectDialog);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const submit = () => el.querySelector('form')!.dispatchEvent(new Event('submit'));

    submit();
    await fixture.whenStable();
    expect(close).not.toHaveBeenCalled();
    expect(el.textContent).toContain('Escribe un comentario');

    const textarea = el.querySelector('textarea')!;
    textarea.value = '  Revisa el martes  ';
    textarea.dispatchEvent(new Event('input'));
    submit();
    expect(close).toHaveBeenCalledWith('Revisa el martes');
  });
});
