package cl.consultores.invoice;

import java.time.Clock;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import cl.consultores.sii.SiiDteGateway;
import cl.consultores.sii.SiiTracking;

/**
 * Asks SII about every document still waiting for a verdict. Polling the database (rather than a
 * timer per invoice) survives restarts: nothing waiting is ever forgotten.
 */
@Component
class SiiStatusPoller {

    private static final Logger log = LoggerFactory.getLogger(SiiStatusPoller.class);

    private final InvoiceRepository invoices;
    private final SiiDteGateway sii;
    private final TransactionTemplate tx;
    private final Clock clock;

    SiiStatusPoller(InvoiceRepository invoices, SiiDteGateway sii, TransactionTemplate tx, Clock clock) {
        this.invoices = invoices;
        this.sii = sii;
        this.tx = tx;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.sii.mock.poll-every:2s}", initialDelayString = "${app.sii.mock.poll-every:2s}")
    void poll() {
        pollAt(clock.instant());
    }

    /** One transaction per invoice, so a conflict on one does not hold up the others. */
    int pollAt(Instant now) {
        int answered = 0;
        for (Long id : invoices.findIdsAwaitingSii()) {
            try {
                Boolean done = tx.execute(status -> {
                    Invoice invoice = invoices.findById(id).orElseThrow();
                    var tracking = new SiiTracking(invoice.getSiiTrackId(), invoice.getClient().getRut(),
                            invoice.getSiiSentAt());
                    return sii.status(tracking, now).map(answer -> {
                        invoice.siiAnswered(answer);
                        return true;
                    }).orElse(false);
                });
                if (Boolean.TRUE.equals(done)) {
                    answered++;
                }
            } catch (OptimisticLockingFailureException e) {
                // Someone voided or reloaded it at the same moment; the next round tries again.
                log.debug("SII status for invoice {} deferred: {}", id, e.getMessage());
            }
        }
        return answered;
    }
}
