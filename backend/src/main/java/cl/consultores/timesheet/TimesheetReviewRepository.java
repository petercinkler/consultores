package cl.consultores.timesheet;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TimesheetReviewRepository extends JpaRepository<TimesheetReview, Long> {

    @Query("""
            select r from TimesheetReview r
              join fetch r.timesheet t
              join fetch t.contractor c
              join fetch c.user
              join fetch r.project p
              join fetch p.client
            where p.manager.id = :managerId and r.status in :statuses
            order by t.weekStart desc, c.user.displayName
            """)
    List<TimesheetReview> findForManager(@Param("managerId") long managerId,
            @Param("statuses") Collection<ReviewStatus> statuses);
}
