package cl.consultores.uf;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

interface UfValueRepository extends JpaRepository<UfValue, LocalDate> {

    List<UfValue> findByDateLessThanEqualOrderByDateDesc(LocalDate date, Limit limit);
}
