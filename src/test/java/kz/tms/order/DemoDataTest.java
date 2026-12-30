package kz.tms.order;

import kz.tms.IntegrationTest;
import kz.tms.report.Report;
import kz.tms.report.ReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Тестовые данные должны давать цифры, которые записаны в README. */
@ActiveProfiles({"test", "demo"})
class DemoDataTest extends IntegrationTest {

    @Autowired
    private DemoDataLoader loader;
    @Autowired
    private ReportService reportService;

    @Test
    @DisplayName("Отчёт по тестовым данным совпадает с README")
    void reportMatchesReadme() throws Exception {
        jdbc.execute("truncate table app_user cascade");
        loader.run(null);

        Report report = reportService.build(TODAY.minusDays(6), TODAY);
        assertThat(report.total()).isEqualTo(new Report.Totals(4, 3, 3, 5));
        assertThat(report.couriers()).containsExactly(
                new Report.CourierLine("Аскар Курьер", new Report.Totals(2, 2, 1, 2)),
                new Report.CourierLine("Иван Курьер", new Report.Totals(2, 1, 2, 3)));
        assertThat(report.reasons())
                .containsEntry(FailureReason.ABSENT, 2L)
                .containsEntry(FailureReason.NO_ANSWER, 2L)
                .containsEntry(FailureReason.WRONG_ADDRESS, 1L)
                .containsEntry(FailureReason.REFUSED, 0L)
                .containsEntry(FailureReason.OTHER, 0L);
    }

    @Test
    @DisplayName("Повторный запуск не дублирует данные")
    void loadsOnce() throws Exception {
        long before = users.count();
        loader.run(null);
        assertThat(users.count()).isEqualTo(before);
        open(dispatcher, "/dispatcher").andExpect(status().isOk());
    }
}
