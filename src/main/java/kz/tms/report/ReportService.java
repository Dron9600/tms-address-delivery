package kz.tms.report;

import kz.tms.config.TmsProperties;
import kz.tms.order.AttemptRepository;
import kz.tms.order.FailureReason;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final AttemptRepository attempts;
    private final TmsProperties properties;

    /** Обе даты входят в период. */
    @Transactional(readOnly = true)
    public Report build(LocalDate from, LocalDate to) {
        List<ReportRow> rows = attempts.findReportRows(
                from.atStartOfDay(properties.zone()).toInstant(),
                to.plusDays(1).atStartOfDay(properties.zone()).toInstant());
        return Report.of(from, to, rows, properties.zone());
    }

    /** Точка с запятой и BOM нужны, чтобы русский Excel сразу открыл файл по столбцам. */
    public String toCsv(Report report) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        line(csv, "Период", report.from(), report.to());
        line(csv);
        line(csv, "Курьер", "Вручено", "Вовремя", "С первой попытки", "Неудачных попыток");
        report.couriers().forEach(courier -> totals(csv, courier.name(), courier.totals()));
        totals(csv, "Итого", report.total());
        line(csv);
        line(csv, "Причина невручения", "Попыток");
        for (FailureReason reason : FailureReason.values()) {
            line(csv, reason.getTitle(), report.reasons().get(reason));
        }
        return csv.toString();
    }

    private static void totals(StringBuilder csv, String name, Report.Totals totals) {
        line(csv, name, totals.delivered(), totals.onTime(), totals.firstAttempt(), totals.failed());
    }

    private static void line(StringBuilder csv, Object... cells) {
        csv.append(Stream.of(cells).map(ReportService::cell).collect(Collectors.joining(";"))).append("\r\n");
    }

    private static String cell(Object value) {
        String text = String.valueOf(value);
        // Excel выполняет ячейки, которые начинаются с этих знаков, как формулы
        if (value instanceof String && !text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return text.matches("(?s).*[;\"\r\n].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
    }
}
