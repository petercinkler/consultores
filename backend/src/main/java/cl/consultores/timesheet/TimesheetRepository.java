package cl.consultores.timesheet;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

interface TimesheetRepository extends JpaRepository<Timesheet, Long> {

    Optional<Timesheet> findByContractorIdAndWeekStart(long contractorId, LocalDate weekStart);

    List<Timesheet> findByContractorIdOrderByWeekStartDesc(long contractorId, Limit limit);

    /**
     * Row lock for deciding a review: two managers approving their parts of the same week at the
     * same moment must not both conclude "the other part is still pending".
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Timesheet t where t.id = :id")
    Optional<Timesheet> findForUpdate(@Param("id") long id);
}
