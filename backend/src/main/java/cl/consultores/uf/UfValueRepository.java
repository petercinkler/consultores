package cl.consultores.uf;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

interface UfValueRepository extends JpaRepository<UfValue, LocalDate> {
}
