package cl.consultores.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import cl.consultores.invoice.InvoicePdf.Language;
import cl.consultores.invoice.InvoicePdf.Rendered;
import cl.consultores.invoice.InvoiceViews.ClientInfo;
import cl.consultores.invoice.InvoiceViews.DetailLine;
import cl.consultores.invoice.InvoiceViews.InvoiceDetail;
import cl.consultores.invoice.InvoiceViews.Sii;

class InvoicePdfTest {

    private final InvoicePdf pdf = new InvoicePdf(new IssuerProperties(null, null, null, null));

    @Test
    void facturaInUfInSpanish() throws Exception {
        Rendered r = pdf.render(factura(), Language.ES);
        String text = text(r);
        assertThat(r.filename()).isEqualTo("factura-1001.pdf");
        assertThat(text).contains("Consultores Demo SpA", "RUT 76.999.888-8", "Factura (simulada)", "N.º 1001",
                "Fintech Demo SpA", "RUT 77.123.456-9", "Av. Providencia 1200, Providencia",
                "15 de diciembre de 2026", "API de pagos — María González", "7,5", "UF 0,8534", "$262.514",
                "UF 6,4005", "Neto", "$1.000.778", "IVA (19 %)", "$190.148", "Total", "$1.190.926",
                "UF del 15 de diciembre de 2026: $41.014,68", "Pagada el 15 de diciembre de 2026",
                "Folio 1001", "SIM-9893275648", "aceptada", "SIMULADO", "No es un documento tributario electrónico");
        save(r);
    }

    @Test
    void factureInEnglishUsesEnglishFormats() throws Exception {
        Rendered r = pdf.render(factura(), Language.EN);
        String text = text(r);
        assertThat(r.filename()).isEqualTo("invoice-1001.pdf");
        assertThat(text).contains("Invoice (factura, simulated)", "No. 1001", "December 15, 2026", "Net",
                "$1,000,778", "VAT (19 %)", "$1,190,926", "UF 0.8534", "Paid on December 15, 2026", "SIMULATED",
                "not an electronic tax document");
        assertThat(text).doesNotContain("Factura (simulada)");
        save(r);
    }

    @Test
    void voidBoletaShowsWithholdingAndVoidMark() throws Exception {
        InvoiceDetail f = factura();
        InvoiceDetail boleta = new InvoiceDetail(f.id(), 1002, f.client(), f.periodFrom(), f.periodTo(),
                DocumentType.BOLETA_HONORARIOS, InvoiceCurrency.CLP, f.issueDate(), null, null,
                new BigDecimal("15.25"),
                List.of(new DetailLine(3L, "Auditoría de datos", 1L, "María González", "Auditoría — María González",
                        new BigDecimal("6"), new BigDecimal("35000"), new BigDecimal("210000"), 210000)),
                new BigDecimal("210000"), 210000, 0, 32025, 210000, 177975, InvoiceStatus.VOID, "Rodrigo Soto",
                Instant.parse("2026-12-15T13:00:00Z"), null, Instant.parse("2026-12-15T14:00:00Z"),
                "Rechazada por el SII", new Sii(SiiStatus.RECHAZADO, 1002, "SIM-1", Instant.now(), Instant.now(),
                        "RUT receptor rechazado", true),
                2);
        Rendered r = pdf.render(boleta, Language.ES);
        String text = text(r);
        assertThat(r.filename()).isEqualTo("boleta-1002.pdf");
        assertThat(text).contains("Boleta de honorarios", "(simulada)", "Honorario bruto", "$210.000",
                "Retención (15,25 %)", "-$32.025", "Líquido a pagar", "$177.975", "Anulada: Rechazada por el SII",
                "rechazada", "ANULADA", "SIMULADO");
        assertThat(text).doesNotContain("IVA");
        save(r);
    }

    private static InvoiceDetail factura() {
        return new InvoiceDetail(7L, 1001,
                new ClientInfo(2L, "77123456-9", "Fintech Demo SpA", "Servicios de pago", "Av. Providencia 1200",
                        "Providencia"),
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 15), DocumentType.FACTURA, InvoiceCurrency.UF,
                LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15), new BigDecimal("41014.68"),
                new BigDecimal("19.00"),
                List.of(new DetailLine(1L, "API de pagos", 1L, "María González",
                        "API de pagos — María González (23/11–27/11)", new BigDecimal("7.50"),
                        new BigDecimal("0.8534"), new BigDecimal("6.4005"), 262514),
                        new DetailLine(1L, "API de pagos", 2L, "Felipe Rojas",
                                "API de pagos — Felipe Rojas (23/11–27/11)", new BigDecimal("20.00"),
                                new BigDecimal("0.9000"), new BigDecimal("18.0000"), 738264)),
                new BigDecimal("24.4005"), 1000778, 190148, 0, 1190926, 1190926, InvoiceStatus.PAID, "Rodrigo Soto",
                Instant.parse("2026-12-15T13:00:00Z"), LocalDate.of(2026, 12, 15), null, null,
                new Sii(SiiStatus.ACEPTADO, 1001, "SIM-9893275648", Instant.now(), Instant.now(),
                        "DTE recibido (aceptación simulada)", true),
                3);
    }

    private static String text(Rendered r) throws Exception {
        assertThat(new String(r.bytes(), 0, 5)).isEqualTo("%PDF-");
        PdfReader reader = new PdfReader(r.bytes());
        try {
            StringBuilder sb = new StringBuilder();
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                sb.append(extractor.getTextFromPage(page)).append('\n');
            }
            return sb.toString();
        } finally {
            reader.close();
        }
    }

    /** Set INVOICE_PDF_DIR to look at the rendered files. */
    private static void save(Rendered r) throws Exception {
        String dir = System.getenv("INVOICE_PDF_DIR");
        if (dir != null) {
            Files.write(Path.of(dir, r.filename().replace(".pdf", "") + "-" + r.bytes().length % 1000 + ".pdf"), r.bytes());
        }
    }
}
