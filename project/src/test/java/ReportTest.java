import static ru.psb.testit.metrics.Main.printProjectTestCaseModelInfo;

import java.time.LocalDate;
import java.time.OffsetTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.psb.testit.metrics.UserSelectionData;
import ru.psb.testit.metrics.enums.TestType;

public class ReportTest {

    @Test
    public void test() {

        String projectId = "8304";
        int minAttempts = 0;
        var localDate = LocalDate.now();
        var localDateTo = localDate.atTime(OffsetTime.MAX);
        var localDateFrom = localDate.minusMonths(30).atTime(OffsetTime.MIN);

        UserSelectionData data = new UserSelectionData(List.of(), List.of(TestType.REGRESS), List.of(), true, 2, 12);

        printProjectTestCaseModelInfo(
                projectId,
                null,
                minAttempts,
                Integer.MAX_VALUE,
                localDateFrom,
                localDateTo,
                LocalDate.now().minusDays(0).atTime(OffsetTime.MAX),
                data);
    }
}
