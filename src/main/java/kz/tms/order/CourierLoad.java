package kz.tms.order;

import java.time.LocalDate;
import java.util.List;

/** Незавершённые заявки курьеров по датам и интервалам. */
public record CourierLoad(List<LoadRow> rows) {

    public long on(Long courierId, LocalDate date) {
        return rows.stream()
                .filter(row -> row.courierId().equals(courierId) && row.date().equals(date))
                .mapToLong(LoadRow::count).sum();
    }

    public long on(Long courierId, LocalDate date, TimeSlot slot) {
        return rows.stream()
                .filter(row -> row.courierId().equals(courierId) && row.date().equals(date) && row.slot() == slot)
                .mapToLong(LoadRow::count).sum();
    }
}
