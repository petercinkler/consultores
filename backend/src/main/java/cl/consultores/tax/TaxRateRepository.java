package cl.consultores.tax;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TaxRateRepository extends JpaRepository<TaxRate, Long> {

    List<TaxRate> findByKindOrderByValidFrom(TaxKind kind);

    /** At most one row matches: the tax_rate_no_overlap constraint guarantees it. */
    @Query("""
            select t from TaxRate t
            where t.kind = :kind and t.validFrom <= :date and (t.validTo is null or t.validTo > :date)
            """)
    Optional<TaxRate> findInForce(@Param("kind") TaxKind kind, @Param("date") LocalDate date);
}
