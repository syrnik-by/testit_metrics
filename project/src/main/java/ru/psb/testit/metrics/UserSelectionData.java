package ru.psb.testit.metrics;

import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.psb.testit.metrics.enums.TestType;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserSelectionData {
    private List<String> selectedPriorities;
    private List<TestType> selectedTestTypes;
    private List<UUID> selectedSectionIds;
    private boolean confirmed;
    private int parentCountLimit;
    private int releasesCountPerYear;
}
