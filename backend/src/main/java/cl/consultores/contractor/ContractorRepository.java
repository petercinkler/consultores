package cl.consultores.contractor;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import cl.consultores.shared.chile.Rut;

public interface ContractorRepository extends JpaRepository<Contractor, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Contractor> findByUserId(Long userId);

    Optional<Contractor> findByRut(Rut rut);

    @EntityGraph(attributePaths = "user")
    @Query("select c from Contractor c order by c.user.displayName")
    List<Contractor> findAllWithUser();
}
