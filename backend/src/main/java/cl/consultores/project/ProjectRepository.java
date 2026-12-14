package cl.consultores.project;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    @EntityGraph(attributePaths = { "client", "manager", "contractors", "contractors.user" })
    @Query("select p from Project p order by p.client.razonSocial, p.name")
    List<Project> findAllForAdmin();

    /** Active projects a contractor may log hours on. */
    @EntityGraph(attributePaths = "client")
    @Query("""
            select p from Project p join p.contractors c
            where c.id = :contractorId and p.active = true
            order by p.client.razonSocial, p.name
            """)
    List<Project> findActiveForContractor(@Param("contractorId") long contractorId);
}
