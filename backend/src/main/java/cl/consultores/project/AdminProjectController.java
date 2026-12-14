package cl.consultores.project;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

import cl.consultores.client.Client;
import cl.consultores.client.ClientRepository;
import cl.consultores.contractor.Contractor;
import cl.consultores.contractor.ContractorRepository;
import cl.consultores.shared.web.BusinessRuleException;
import cl.consultores.shared.web.NotFoundException;
import cl.consultores.shared.web.Versions;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/admin/projects")
@PreAuthorize("hasRole('ADMIN')")
@Transactional
class AdminProjectController {

    private final ProjectRepository projects;
    private final ClientRepository clients;
    private final AppUserRepository users;
    private final ContractorRepository contractors;

    AdminProjectController(ProjectRepository projects, ClientRepository clients, AppUserRepository users,
            ContractorRepository contractors) {
        this.projects = projects;
        this.clients = clients;
        this.users = users;
        this.contractors = contractors;
    }

    @GetMapping
    @Transactional(readOnly = true)
    List<ProjectResponse> list() {
        return projects.findAllForAdmin().stream().map(ProjectResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProjectResponse create(@Valid @RequestBody ProjectRequest request) {
        Project project = new Project(client(request.clientId()), request.name().trim(), manager(request.managerId()));
        apply(project, request);
        return ProjectResponse.from(projects.saveAndFlush(project));
    }

    @PutMapping("/{id}")
    ProjectResponse update(@PathVariable long id, @Valid @RequestBody ProjectRequest request) {
        Project project = projects.findById(id)
                .orElseThrow(() -> new NotFoundException("project.not-found", "No project " + id));
        Versions.check(request.version(), project.getVersion());
        apply(project, request);
        return ProjectResponse.from(projects.saveAndFlush(project));
    }

    private void apply(Project project, ProjectRequest request) {
        Set<Contractor> assigned = new HashSet<>(contractors.findAllById(request.contractorIds()));
        if (assigned.size() != request.contractorIds().size()) {
            throw new NotFoundException("contractor.not-found", "Unknown contractor in " + request.contractorIds());
        }
        project.update(client(request.clientId()), request.name().trim(), manager(request.managerId()),
                request.active() == null || request.active(), assigned);
    }

    private Client client(long id) {
        return clients.findById(id).orElseThrow(() -> new NotFoundException("client.not-found", "No client " + id));
    }

    private AppUser manager(long id) {
        AppUser user = users.findById(id).orElseThrow(() -> new NotFoundException("user.not-found", "No user " + id));
        if (user.getRole() != Role.MANAGER) {
            throw new BusinessRuleException("project.manager-invalid", "User " + id + " is not a manager");
        }
        return user;
    }

    record ProjectRequest(
            @NotNull Long clientId,
            @NotBlank @Size(max = 150) String name,
            @NotNull Long managerId,
            Boolean active,
            @NotNull Set<Long> contractorIds,
            Long version) {
    }

    record ProjectResponse(Long id, Long clientId, String clientName, String name, Long managerId, String managerName,
            boolean active, List<Assigned> contractors, long version) {

        static ProjectResponse from(Project p) {
            List<Assigned> assigned = p.getContractors().stream()
                    .map(c -> new Assigned(c.getId(), c.getUser().getDisplayName()))
                    .sorted((a, b) -> a.name().compareTo(b.name()))
                    .toList();
            return new ProjectResponse(p.getId(), p.getClient().getId(), p.getClient().getRazonSocial(), p.getName(),
                    p.getManager().getId(), p.getManager().getDisplayName(), p.isActive(), assigned, p.getVersion());
        }
    }

    record Assigned(Long id, String name) {
    }
}
