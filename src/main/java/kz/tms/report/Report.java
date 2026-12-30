package kz.tms.report;

import kz.tms.order.FailureReason;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Показатели за период: общие, по курьерам и по причинам невручения. */
public record Report(LocalDate from, LocalDate to, Totals total, List<CourierLine> couriers,
                     Map<FailureReason, Long> reasons) {

    public record Totals(long delivered, long onTime, long firstAttempt, long failed) {
    }

    public record CourierLine(String name, Totals totals) {
    }

    static Report of(LocalDate from, LocalDate to, List<ReportRow> rows, ZoneId zone) {
        List<CourierLine> couriers = rows.stream()
                .collect(Collectors.groupingBy(ReportRow::courierId)).values().stream()
                .map(own -> new CourierLine(own.getFirst().courierName(), count(own, zone)))
                .sorted(Comparator.comparing(CourierLine::name))
                .toList();

        Map<FailureReason, Long> reasons = new EnumMap<>(FailureReason.class);
        for (FailureReason reason : FailureReason.values()) {
            reasons.put(reason, rows.stream().filter(row -> row.reason() == reason).count());
        }
        return new Report(from, to, count(rows, zone), couriers, reasons);
    }

    private static Totals count(Collection<ReportRow> rows, ZoneId zone) {
        List<ReportRow> delivered = rows.stream().filter(ReportRow::delivered).toList();
        long onTime = delivered.stream()
                .filter(row -> !row.plannedSlot().endedBy(row.plannedDate(), row.finishedAt().atZone(zone).toLocalDateTime()))
                .count();
        long firstAttempt = delivered.stream().filter(row -> row.attemptNo() == 1).count();
        return new Totals(delivered.size(), onTime, firstAttempt, rows.size() - delivered.size());
    }
}
