package cl.consultores.project;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import cl.consultores.client.Client;
import cl.consultores.contractor.Contractor;
import cl.consultores.user.AppUser;

/** Work for one client, led by one manager, who approves the hours logged on it. */
@Entity
@Table(name = "project")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id")
    private Client client;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id")
    private AppUser manager;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToMany
    @JoinTable(name = "project_contractor", joinColumns = @JoinColumn(name = "project_id"),
            inverseJoinColumns = @JoinColumn(name = "contractor_id"))
    private Set<Contractor> contractors = new HashSet<>();

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Project() {
    }

    public Project(Client client, String name, AppUser manager) {
        this.client = client;
        this.name = name;
        this.manager = manager;
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public void update(Client client, String name, AppUser manager, boolean active, Set<Contractor> contractors) {
        this.client = client;
        this.name = name;
        this.manager = manager;
        this.active = active;
        this.contractors.retainAll(contractors);
        this.contractors.addAll(contractors);
    }

    public boolean isManagedBy(long userId) {
        return manager.getId() == userId;
    }

    public Long getId() {
        return id;
    }

    public Client getClient() {
        return client;
    }

    public String getName() {
        return name;
    }

    public AppUser getManager() {
        return manager;
    }

    public boolean isActive() {
        return active;
    }

    public Set<Contractor> getContractors() {
        return contractors;
    }

    public long getVersion() {
        return version;
    }
}
