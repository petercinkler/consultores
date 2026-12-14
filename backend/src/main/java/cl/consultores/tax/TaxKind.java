package cl.consultores.tax;

public enum TaxKind {
    /** Impuesto al Valor Agregado, added on top of a factura's neto. */
    IVA,
    /** Retention withheld from a boleta de honorarios' bruto and paid by the client to SII. */
    RETENCION_HONORARIOS
}
