package cl.consultores.client;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.consultores.shared.chile.Rut;

public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByRut(Rut rut);
}
