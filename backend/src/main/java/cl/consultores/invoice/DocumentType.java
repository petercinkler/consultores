package cl.consultores.invoice;

public enum DocumentType {
    /** Factura afecta: IVA is added on top of the neto. */
    FACTURA,
    /** Boleta de honorarios: no IVA; the client withholds the retention and pays it to SII. */
    BOLETA_HONORARIOS
}
