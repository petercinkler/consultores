export type DocumentType = 'FACTURA' | 'BOLETA_HONORARIOS';
export type RateCurrency = 'CLP' | 'UF';

export function documentTypeLabel(type: DocumentType): string {
  return type === 'FACTURA'
    ? $localize`:@@doc.factura:Factura`
    : $localize`:@@doc.boleta:Boleta de honorarios`;
}
