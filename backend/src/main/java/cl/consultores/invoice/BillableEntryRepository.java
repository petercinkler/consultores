package cl.consultores.invoice;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.consultores.timesheet.TimeEntry;

/**
 * Hours that can go on an invoice: logged in a fully APPROVED week (approved weeks are locked, so
 * the hours cannot change after billing) and not yet billed by an invoice that is still in force.
 */
interface BillableEntryRepository extends JpaRepository<TimeEntry, Long> {

    /**
     * @param managerId only projects this manager leads; ignored when {@code allProjects}
     */
    @Query("""
            select e from TimeEntry e
            join fetch e.timesheet t
            join fetch t.contractor k
            join fetch k.user
            join fetch e.project p
            where p.client.id = :clientId
              and t.status = cl.consultores.timesheet.TimesheetStatus.APPROVED
              and e.workDate between :from and :to
              and (:allProjects = true or p.manager.id = :managerId)
              and not exists (select 1 from InvoiceLine l join l.entryIds x where x = e.id)
            order by p.name, k.id, e.workDate
            """)
    List<TimeEntry> findBillable(@Param("clientId") long clientId, @Param("from") LocalDate from,
            @Param("to") LocalDate to, @Param("allProjects") boolean allProjects, @Param("managerId") long managerId);
}
