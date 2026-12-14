package cl.consultores.client;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import cl.consultores.shared.chile.Rut;
import cl.consultores.shared.chile.RutConverter;

/** A company that is billed: the receptor of facturas and boletas. */
@Entity
@Table(name = "client")
public class Client {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = RutConverter.class)
    @Column(nullable = false, unique = true)
    private Rut rut;

    @Column(name = "razon_social", nullable = false)
    private String razonSocial;

    private String giro;
    private String direccion;
    private String comuna;

    @Column(nullable = false)
    private boolean active = true;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Client() {
    }

    public Client(Rut rut, String razonSocial) {
        this.rut = rut;
        this.razonSocial = razonSocial;
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public void update(Rut rut, String razonSocial, String giro, String direccion, String comuna, boolean active) {
        this.rut = rut;
        this.razonSocial = razonSocial;
        this.giro = giro;
        this.direccion = direccion;
        this.comuna = comuna;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public Rut getRut() {
        return rut;
    }

    public String getRazonSocial() {
        return razonSocial;
    }

    public String getGiro() {
        return giro;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getComuna() {
        return comuna;
    }

    public boolean isActive() {
        return active;
    }

    public long getVersion() {
        return version;
    }
}
