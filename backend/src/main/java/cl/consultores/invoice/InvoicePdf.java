package cl.consultores.invoice;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.ResourceBundle;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfGState;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import cl.consultores.invoice.InvoiceViews.DetailLine;
import cl.consultores.invoice.InvoiceViews.InvoiceDetail;
import cl.consultores.shared.chile.Rut;

/**
 * The invoice as a printable PDF, in Spanish or English. Every page carries a "simulated, not a tax
 * document" watermark and footer: this is a demo, and no real DTE is ever issued or sent to SII.
 */
@Component
public class InvoicePdf {

    /** Supported languages: {@code es} (default) and {@code en}. */
    public enum Language {
        ES(Locale.of("es", "CL"), Locale.of("es")), EN(Locale.US, Locale.ENGLISH);

        final Locale format;
        final Locale bundle;

        Language(Locale format, Locale bundle) {
            this.format = format;
            this.bundle = bundle;
        }

        public static Language of(String tag) {
            return tag != null && tag.toLowerCase(Locale.ROOT).startsWith("en") ? EN : ES;
        }
    }

    public record Rendered(byte[] bytes, String filename) {
    }

    private static final Color INK = new Color(0x1b, 0x1b, 0x1f);
    private static final Color MUTED = new Color(0x5f, 0x5f, 0x68);
    private static final Color RULE = new Color(0xc8, 0xc8, 0xd0);
    private static final Color HEADER_BG = new Color(0xee, 0xee, 0xf4);
    private static final Color WATERMARK = new Color(0xb0, 0x20, 0x20);

    private final IssuerProperties issuer;

    InvoicePdf(IssuerProperties issuer) {
        this.issuer = issuer;
    }

    public Rendered render(InvoiceDetail d, Language language) {
        Texts t = new Texts(language);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 54, 54, 54, 72);
        PdfWriter writer = PdfWriter.getInstance(doc, out);
        writer.setPageEvent(new Decorations(t, d.status() == InvoiceStatus.VOID));
        doc.addTitle(t.get("title." + d.documentType()) + " " + t.get("number", d.number()));
        doc.addAuthor(issuer.name());
        doc.addCreator("Consultores");
        doc.open();
        // Document language, for screen readers and text extraction.
        writer.getExtraCatalog().put(PdfName.LANG, new PdfString(language == Language.EN ? "en" : "es-CL"));

        doc.add(header(d, t));
        doc.add(spacer(14));
        doc.add(client(d, t));
        doc.add(spacer(14));
        doc.add(lines(d, t));
        doc.add(spacer(8));
        doc.add(totals(d, t));
        if (d.ufValue() != null) {
            Paragraph uf = new Paragraph(t.get("uf", t.date(d.ufDate()), t.decimal(d.ufValue(), 2, "$")),
                    font(8, Font.NORMAL, MUTED));
            uf.setAlignment(Element.ALIGN_RIGHT);
            doc.add(uf);
        }
        doc.add(spacer(14));
        doc.add(status(d, t));

        doc.close();
        String file = t.get("file." + d.documentType()) + "-" + d.number() + ".pdf";
        return new Rendered(out.toByteArray(), file);
    }

    private PdfPTable header(InvoiceDetail d, Texts t) {
        PdfPTable table = table(new float[] { 3, 2 });
        PdfPCell firm = cell();
        firm.addElement(new Paragraph(issuer.name(), font(14, Font.BOLD, INK)));
        firm.addElement(small(t.get("rut", Rut.parse(issuer.rut()).formatted())));
        firm.addElement(small(issuer.giro()));
        firm.addElement(small(issuer.address()));
        table.addCell(firm);

        PdfPCell box = cell();
        box.setBorder(Rectangle.BOX);
        box.setBorderColor(INK);
        box.setBorderWidth(1.2f);
        box.setPadding(10);
        Paragraph title = new Paragraph(t.get("title." + d.documentType()), font(12, Font.BOLD, INK));
        title.setAlignment(Element.ALIGN_CENTER);
        Paragraph number = new Paragraph(t.get("number", d.number()), font(16, Font.BOLD, INK));
        number.setAlignment(Element.ALIGN_CENTER);
        box.addElement(title);
        box.addElement(number);
        table.addCell(box);
        return table;
    }

    private PdfPTable client(InvoiceDetail d, Texts t) {
        PdfPTable table = table(new float[] { 1.1f, 2.6f, 1.2f, 2.6f });
        label(table, t.get("client"));
        value(table, d.client().razonSocial() + "\n" + t.get("rut", Rut.parse(d.client().rut()).formatted()));
        label(table, t.get("issueDate"));
        value(table, t.date(d.issueDate()));
        label(table, t.get("giro"));
        value(table, nullToDash(d.client().giro()));
        label(table, t.get("period"));
        value(table, t.get("period.value", t.date(d.periodFrom()), t.date(d.periodTo())));
        label(table, t.get("address"));
        value(table, nullToDash(join(d.client().direccion(), d.client().comuna())));
        label(table, t.get("currency"));
        value(table, d.currency().name());
        return table;
    }

    private PdfPTable lines(InvoiceDetail d, Texts t) {
        PdfPTable table = table(new float[] { 6, 1.2f, 1.8f, 2.2f });
        table.setHeaderRows(1);
        for (String key : new String[] { "col.description", "col.hours", "col.rate", "col.amount" }) {
            PdfPCell h = new PdfPCell(new Phrase(t.get(key), font(9, Font.BOLD, INK)));
            h.setBackgroundColor(HEADER_BG);
            h.setBorder(Rectangle.BOTTOM);
            h.setBorderColor(RULE);
            h.setPadding(6);
            h.setHorizontalAlignment(key.equals("col.description") ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            table.addCell(h);
        }
        boolean uf = d.currency() == InvoiceCurrency.UF;
        for (DetailLine l : d.lines()) {
            PdfPCell desc = lineCell(Element.ALIGN_LEFT);
            desc.addElement(new Paragraph(l.description(), font(9, Font.NORMAL, INK)));
            desc.addElement(new Paragraph(l.projectName() + " · " + l.contractorName(), font(7.5f, Font.NORMAL, MUTED)));
            table.addCell(desc);
            table.addCell(lineCell(t.decimal(l.hours(), 0, 2, ""), Element.ALIGN_RIGHT));
            table.addCell(lineCell(uf ? t.decimal(l.rate(), 4, "UF ") : t.clp(l.rate().longValue()), Element.ALIGN_RIGHT));
            PdfPCell amount = lineCell(Element.ALIGN_RIGHT);
            Paragraph clp = new Paragraph(t.clp(l.amountClp()), font(9, Font.NORMAL, INK));
            clp.setAlignment(Element.ALIGN_RIGHT);
            amount.addElement(clp);
            if (uf) {
                Paragraph inUf = new Paragraph(t.decimal(l.amount(), 4, "UF "), font(7.5f, Font.NORMAL, MUTED));
                inUf.setAlignment(Element.ALIGN_RIGHT);
                amount.addElement(inUf);
            }
            table.addCell(amount);
        }
        return table;
    }

    private PdfPTable totals(InvoiceDetail d, Texts t) {
        PdfPTable table = new PdfPTable(new float[] { 2, 1.4f });
        table.setWidthPercentage(45);
        table.setHorizontalAlignment(Element.ALIGN_RIGHT);
        String percent = t.decimal(d.taxPercent(), 0, 2, "");
        if (d.documentType() == DocumentType.FACTURA) {
            totalRow(table, t.get("neto"), t.clp(d.subtotalClp()), false);
            totalRow(table, t.get("iva", percent), t.clp(d.iva()), false);
            totalRow(table, t.get("total"), t.clp(d.total()), true);
        } else {
            totalRow(table, t.get("bruto"), t.clp(d.subtotalClp()), false);
            totalRow(table, t.get("retencion", percent), "-" + t.clp(d.retencion()), false);
            totalRow(table, t.get("liquido"), t.clp(d.payable()), true);
        }
        return table;
    }

    private PdfPTable status(InvoiceDetail d, Texts t) {
        PdfPTable table = table(new float[] { 1.3f, 6 });
        label(table, t.get("status"));
        value(table, switch (d.status()) {
            case ISSUED -> t.get("status.ISSUED");
            case PAID -> t.get("status.PAID", t.date(d.paidOn()));
            case VOID -> t.get("status.VOID", d.voidReason());
        });
        label(table, t.get("sii"));
        value(table, t.get("sii.value", String.valueOf(d.sii().folio()), d.sii().trackId(),
                t.get("sii." + d.sii().status())));
        return table;
    }

    /** Watermark under the content and the disclaimer and page number in the footer, on every page. */
    private static final class Decorations extends PdfPageEventHelper {
        private final Texts t;
        private final boolean voided;
        private final BaseFont base;

        Decorations(Texts t, boolean voided) {
            this.t = t;
            this.voided = voided;
            this.base = font(10, Font.NORMAL, INK).getCalculatedBaseFont(false);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            Rectangle page = document.getPageSize();
            PdfContentByte under = writer.getDirectContentUnder();
            under.saveState();
            PdfGState faint = new PdfGState();
            faint.setFillOpacity(0.12f);
            under.setGState(faint);
            under.setColorFill(WATERMARK);
            under.beginText();
            float x = page.getWidth() / 2;
            float y = page.getHeight() / 2;
            if (voided) {
                under.setFontAndSize(base, 72);
                under.showTextAligned(Element.ALIGN_CENTER, t.get("watermark.void"), x - 40, y + 50, 35);
            }
            under.setFontAndSize(base, 34);
            under.showTextAligned(Element.ALIGN_CENTER, t.get("watermark"), x, y - (voided ? 40 : 0), 35);
            under.endText();
            under.restoreState();

            ColumnText footer = new ColumnText(writer.getDirectContent());
            footer.setSimpleColumn(document.left(), document.bottom() - 52, document.right(), document.bottom() - 10);
            Paragraph note = new Paragraph(t.get("disclaimer"), font(7.5f, Font.ITALIC, MUTED));
            footer.addElement(note);
            Paragraph number = new Paragraph(t.get("page", writer.getPageNumber()), font(7.5f, Font.NORMAL, MUTED));
            number.setAlignment(Element.ALIGN_RIGHT);
            footer.addElement(number);
            footer.go();
        }
    }

    // ---- small helpers ------------------------------------------------------------------------

    private static Font font(float size, int style, Color color) {
        return new Font(Font.HELVETICA, size, style, color);
    }

    private static Paragraph small(String text) {
        return new Paragraph(text, font(9, Font.NORMAL, MUTED));
    }

    private static Paragraph spacer(float height) {
        Paragraph p = new Paragraph(" ", font(1, Font.NORMAL, INK));
        p.setSpacingAfter(height);
        return p;
    }

    private static PdfPTable table(float[] widths) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        return table;
    }

    private static PdfPCell cell() {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(2);
        return cell;
    }

    private static void label(PdfPTable table, String text) {
        PdfPCell c = new PdfPCell(new Phrase(text, font(8.5f, Font.BOLD, MUTED)));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3);
        table.addCell(c);
    }

    private static void value(PdfPTable table, String text) {
        PdfPCell c = new PdfPCell(new Phrase(text, font(9, Font.NORMAL, INK)));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3);
        table.addCell(c);
    }

    private static PdfPCell lineCell(int align) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(RULE);
        c.setPadding(6);
        c.setHorizontalAlignment(align);
        return c;
    }

    private static PdfPCell lineCell(String text, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, font(9, Font.NORMAL, INK)));
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(RULE);
        c.setPadding(6);
        c.setHorizontalAlignment(align);
        return c;
    }

    private static void totalRow(PdfPTable table, String label, String amount, boolean strong) {
        Font f = font(strong ? 11 : 9.5f, strong ? Font.BOLD : Font.NORMAL, INK);
        PdfPCell l = new PdfPCell(new Phrase(label, f));
        PdfPCell a = new PdfPCell(new Phrase(amount, f));
        for (PdfPCell c : new PdfPCell[] { l, a }) {
            c.setBorder(strong ? Rectangle.TOP : Rectangle.NO_BORDER);
            c.setBorderColor(INK);
            c.setPadding(4);
        }
        a.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(l);
        table.addCell(a);
    }

    private static String join(String a, String b) {
        if (a == null || a.isBlank()) {
            return b;
        }
        return b == null || b.isBlank() ? a : a + ", " + b;
    }

    private static String nullToDash(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    /** Labels and number and date formats for one language. */
    private static final class Texts {
        private final ResourceBundle bundle;
        private final Locale locale;
        private final DateTimeFormatter dates;

        Texts(Language language) {
            // No fallback to the JVM's default locale: Spanish is the base bundle.
            this.bundle = ResourceBundle.getBundle("i18n/invoice-pdf", language.bundle,
                    ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
            this.locale = language.format;
            this.dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale);
        }

        String get(String key, Object... args) {
            String pattern = bundle.getString(key);
            if (args.length == 0) {
                return pattern;
            }
            Object[] plain = new Object[args.length];
            for (int i = 0; i < args.length; i++) {
                // Numbers are formatted by the caller; MessageFormat would group them ("1.001").
                plain[i] = args[i] instanceof Number n ? String.valueOf(n) : args[i];
            }
            return new MessageFormat(pattern, locale).format(plain);
        }

        String date(LocalDate date) {
            return date == null ? "—" : dates.format(date);
        }

        String clp(long pesos) {
            return "$" + NumberFormat.getIntegerInstance(locale).format(pesos);
        }

        String decimal(BigDecimal value, int digits, String prefix) {
            return decimal(value, digits, digits, prefix);
        }

        String decimal(BigDecimal value, int min, int max, String prefix) {
            DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(locale));
            f.setMinimumFractionDigits(min);
            f.setMaximumFractionDigits(max);
            return prefix + f.format(value);
        }
    }
}
