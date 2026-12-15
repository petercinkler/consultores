package cl.consultores.invoice;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The firm that issues the invoices, as printed on the PDF. Defaults to a fictional demo firm.
 *
 * @param rut normalized, e.g. 76999888-8
 */
@ConfigurationProperties("app.issuer")
public record IssuerProperties(String name, String rut, String giro, String address) {

    public IssuerProperties {
        name = name == null || name.isBlank() ? "Consultores Demo SpA" : name;
        rut = rut == null || rut.isBlank() ? "76999888-8" : rut;
        giro = giro == null ? "Servicios de consultoría informática" : giro;
        address = address == null ? "Av. Apoquindo 3000, Las Condes, Santiago" : address;
    }
}
