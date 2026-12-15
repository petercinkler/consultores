package cl.consultores.sii;

import java.time.LocalDate;

import cl.consultores.invoice.DocumentType;
import cl.consultores.shared.chile.Rut;

/** What SII needs to know about a document to accept it. */
public record SiiDocument(long number, DocumentType documentType, Rut receiverRut, LocalDate issueDate, long total) {
}
