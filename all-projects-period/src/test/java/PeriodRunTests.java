import static ru.psb.testit.metrics.TMSPeriodMetricsReverse.getFilter;
import static ru.psb.testit.metrics.TMSPeriodMetricsReverse.testItMetricsDashboardPeriodCSV;

import java.io.FileNotFoundException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.Test;

public class PeriodRunTests {

    @Test
    public void test() {

        var localDateTo = LocalDate.now().withDayOfMonth(1);
        var localDateFrom = localDateTo.minusMonths(11);
        getFilter().put("Статус", "Готов");
        getFilter().put("Статус автоматизации", "Автоматизирован");

        try {
            testItMetricsDashboardPeriodCSV(
                    localDateFrom.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                    localDateTo.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                    Period.of(0, 1, 0),
                    null);
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }
}
