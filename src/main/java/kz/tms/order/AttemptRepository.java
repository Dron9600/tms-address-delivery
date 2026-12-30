package kz.tms.order;

import kz.tms.report.ReportRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<DeliveryAttempt, Long> {

    Optional<DeliveryAttempt> findByOrderIdAndAttemptNo(Long orderId, int attemptNo);

    @Query("""
            select new kz.tms.order.AttemptView(a.attemptNo, a.plannedDate, a.plannedSlot, a.delivered,
                a.reason, a.comment, a.acceptedBy, a.photoType, a.finishedAt, c.name)
            from DeliveryAttempt a join a.courier c
            where a.order.id = :orderId
            order by a.attemptNo
            """)
    List<AttemptView> findViews(Long orderId);

    @Query("""
            select new kz.tms.report.ReportRow(c.id, c.name, a.attemptNo, a.plannedDate, a.plannedSlot,
                a.delivered, a.reason, a.finishedAt)
            from DeliveryAttempt a join a.courier c
            where a.finishedAt >= :from and a.finishedAt < :to
            """)
    List<ReportRow> findReportRows(Instant from, Instant to);
}
