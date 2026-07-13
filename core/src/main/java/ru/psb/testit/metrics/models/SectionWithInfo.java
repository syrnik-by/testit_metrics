package ru.psb.testit.metrics.models;

import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder(toBuilder = true)
@AllArgsConstructor
@NoArgsConstructor
public class SectionWithInfo {
    UUID parentId;
    UUID id;
    String name;
    int testCaseCount;
    int sharedStepCount;
    int checkListCount;
    List<String> sectionParents;
    List<UUID> sectionsAggregated;
    UUID includedIn;
}
