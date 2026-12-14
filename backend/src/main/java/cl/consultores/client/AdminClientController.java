package cl.consultores.client;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.shared.chile.Rut;
import cl.consultores.shared.chile.ValidRut;
import cl.consultores.shared.web.ConflictException;
import cl.consultores.shared.web.NotFoundException;
import cl.consultores.shared.web.Versions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/admin/clients")
@PreAuthorize("hasRole('ADMIN')")
@Transactional
class AdminClientController {

    private final ClientRepository clients;

    AdminClientController(ClientRepository clients) {
        this.clients = clients;
    }

    @GetMapping
    @Transactional(readOnly = true)
    List<ClientResponse> list() {
        return clients.findAll(Sort.by("razonSocial")).stream().map(ClientResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ClientResponse create(@Valid @RequestBody ClientRequest request) {
        Rut rut = Rut.parse(request.rut());
        ensureRutFree(rut, null);
        Client client = new Client(rut, request.razonSocial().trim());
        apply(client, rut, request);
        return ClientResponse.from(clients.saveAndFlush(client));
    }

    @PutMapping("/{id}")
    ClientResponse update(@PathVariable long id, @Valid @RequestBody ClientRequest request) {
        Client client = clients.findById(id)
                .orElseThrow(() -> new NotFoundException("client.not-found", "No client " + id));
        Versions.check(request.version(), client.getVersion());
        Rut rut = Rut.parse(request.rut());
        ensureRutFree(rut, id);
        apply(client, rut, request);
        return ClientResponse.from(clients.saveAndFlush(client));
    }

    private void ensureRutFree(Rut rut, Long ownId) {
        clients.findByRut(rut).filter(other -> !other.getId().equals(ownId)).ifPresent(other -> {
            throw new ConflictException("client.rut-taken", "RUT " + rut + " already belongs to a client");
        });
    }

    private static void apply(Client client, Rut rut, ClientRequest request) {
        client.update(rut, request.razonSocial().trim(), blankToNull(request.giro()), blankToNull(request.direccion()),
                blankToNull(request.comuna()), request.active() == null || request.active());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    record ClientRequest(
            @NotBlank @ValidRut String rut,
            @NotBlank @Size(max = 200) String razonSocial,
            @Size(max = 200) String giro,
            @Size(max = 200) String direccion,
            @Size(max = 100) String comuna,
            Boolean active,
            Long version) {
    }

    record ClientResponse(Long id, String rut, String razonSocial, String giro, String direccion, String comuna,
            boolean active, long version) {

        static ClientResponse from(Client c) {
            return new ClientResponse(c.getId(), c.getRut().normalized(), c.getRazonSocial(), c.getGiro(),
                    c.getDireccion(), c.getComuna(), c.isActive(), c.getVersion());
        }
    }
}
