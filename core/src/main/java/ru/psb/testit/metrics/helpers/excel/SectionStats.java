package ru.psb.testit.metrics.helpers.excel;

import static ru.psb.testit.metrics.helpers.WorkItemUtils.getSectionPath;

import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import ru.psb.testit.metrics.ClientApi;
import ru.psb.testit.metrics.models.SectionWithInfo;

@Data
@AllArgsConstructor
// @NoArgsConstructor(force = true)
public class SectionStats {
    SectionWithInfo sectionModel;

    long automated;
    long total;
    double calculatedDensityOnLastYear;
    double atCoverage;
    String maxPriority;
    String avgPriority;

    public String[] print(List<SectionWithInfo> sections, String projectId) {
        var path = getSectionPath(sectionModel.getId(), sections);
        return new String[] {
            sectionModel.getName(),
            maxPriority,
            avgPriority,
            path,
            url(sectionModel.getId(), projectId),
            String.valueOf(sectionModel.getTestCaseCount()),
            String.valueOf(automated),
            String.valueOf(atCoverage),
            String.valueOf(calculatedDensityOnLastYear)
        };
    }

    private String url(UUID sectionId, String projectId) {
        return ClientApi.getUrl()
                .concat("/projects/")
                .concat(projectId)
                .concat("/tests/section/")
                .concat(sectionId.toString());
    }
}
