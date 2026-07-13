import static ru.psb.at_integration.TaskGeneration.*;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

public class DemoTest {

    // @Disabled
    @Test
    public void demoCreateTest() {
        String projectId = "8304";
        List<String> testPriorities = Arrays.asList("Средний", "Высокий");
        getTestCasesToProcess(
                projectId,
                OffsetDateTime.now().minusDays(14),
                OffsetDateTime.now().minusDays(30));
    }
}
