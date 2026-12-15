package cl.consultores.invoice;

public enum InvoiceStatus {
    /** Issued and sent to SII; waiting for payment. */
    ISSUED,
    /** The client paid. Only an invoice SII accepted can be paid. */
    PAID,
    /** Cancelled; its hours can be invoiced again. */
    VOID
}
