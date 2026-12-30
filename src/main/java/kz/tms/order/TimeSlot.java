package kz.tms.order;

import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
public enum TimeSlot {
    MORNING(9, 13),
    AFTERNOON(13, 18),
    EVENING(18, 22);

    private final LocalTime start;
    private final LocalTime end;

    TimeSlot(int startHour, int endHour) {
        this.start = LocalTime.of(startHour, 0);
        this.end = LocalTime.of(endHour, 0);
    }

    public String getTitle() {
        return start + "–" + end;
    }

    /** Ровно в момент окончания интервал ещё считается действующим. */
    public boolean endedBy(LocalDate date, LocalDateTime moment) {
        return moment.isAfter(date.atTime(end));
    }
}
