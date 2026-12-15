import { TaxKind } from './admin.api';

export function taxKindLabel(kind: TaxKind): string {
  return kind === 'IVA'
    ? $localize`:@@tax.iva:IVA`
    : $localize`:@@tax.retencion:Retención de honorarios`;
}
