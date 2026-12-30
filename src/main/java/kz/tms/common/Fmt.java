package kz.tms.common;

import kz.tms.config.TmsProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Форматирование для шаблонов: ${@fmt.date(...)}. */
@Component("fmt")
@RequiredArgsConstructor
public class Fmt {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final TmsProperties properties;

    public String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    public String dateTime(Instant instant) {
        return instant == null ? "" : DATE_TIME.format(instant.atZone(properties.zone()));
    }

    /** Доля в процентах или прочерк, если делить не на что. */
    public String percent(long part, long total) {
        return total == 0 ? "—" : Math.round(100.0 * part / total) + "%";
    }

    public String mapUrl(String address) {
        String query = properties.city() + ", " + address;
        return "https://2gis.kz/search/" + UriUtils.encodePathSegment(query, StandardCharsets.UTF_8);
    }
}
