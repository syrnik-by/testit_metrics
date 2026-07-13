import static ru.psb.testit.metrics.Main.printRecentChangedWorkItems;

import java.io.File;
import org.junit.jupiter.api.Test;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.metrics.ClientApi;

public class ItemsTests {

    @Test
    public void test() {

        String dayFrom = "01.01.2025";
        String dayTo = "01.06.2025";
        String projectUuid = "52faec05-d509-43e0-8915-4337bc94efba";

        ProjectModel project = ClientApi.getProjectById(projectUuid);
        File csv = printRecentChangedWorkItems(project, dayFrom, dayTo);
    }
}
