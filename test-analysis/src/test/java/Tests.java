import static ru.psb.testit.metrics.TestAnalysis.*;

import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import ru.psb.naumen.service.NaumenTaskApi;
import ru.psb.testit.metrics.CheckBoxStates;

@Tag("integration")
public class Tests {

    @Test
    public void releaseMappingPkb() {

        String projectId = "1057125";
        var filter = new CheckBoxStates(true, true, true);
        checkReleaseByTestAnalysis(projectId, "PKB26.03.26_TK", "PKB", false, false, filter, false, false, "4039285");
    }

    @Test
    @SneakyThrows
    public void releaseMappingPsbc() {

        String projectId = "8304";
        var filter = new CheckBoxStates(true, true, true);
        checkReleaseByTestAnalysis(projectId, "Release_2026.04.18", "PSBCORP", false, true, filter, false, false, "");
    }

    @Test
    @SneakyThrows
    public void planListMappingPsbc() {

        String projectId = "8304";
        var filter = new CheckBoxStates(true, true, false);
        checkReleaseByTestAnalysis(projectId, "Release_2026.05.16", "PSBCORP", false, true, filter, false, false, "");
    }

    @Test
    @SneakyThrows
    public void releaseListMappingPsbc() {

        String projectId = "8304";
        var filter = new CheckBoxStates(true, true, false);
        checkReleaseByTestAnalysis(
                projectId, "Release_2026.06.13(20)", "PSBCORP", false, true, filter, false, false, "4110269");
    }

    @Test
    @SneakyThrows
    public void releaseListMappingPsbc2() {

        String projectId = "8304";
        var filter = new CheckBoxStates(true, true, false);
        checkReleaseByTestAnalysis(projectId, "Release_2026.07.11", "PSBCORP", true, true, filter, false, false, "");
    }

    @Test
    @SneakyThrows
    public void updateBad() {
        var task = NaumenTaskApi.getFindTaskModel("GMtask$203546813");
        updateTaskOnBadState(
                task,
                List.of(
                        "https://tsit-app1/projects/54149/test-plans/4108274",
                        "https://tsit-app1/projects/8304/test-plans/4049235/"));
    }

    @Test
    @SneakyThrows
    public void updateGood() {
        var task = NaumenTaskApi.instance().getFindTaskModel("GMtask$203546813");
        updateTaskWithPlanSection(
                task.getUUID(),
                "https://tsit-app1/projects/8304/tests?isolatedSection=9ad71d44-650f-4387-8cda-efeacce15f33");
    }
}
