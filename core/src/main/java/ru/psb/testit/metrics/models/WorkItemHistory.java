package ru.psb.testit.metrics.models;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import ru.psb.testit.client.model.WorkItemModel;
import ru.psb.testit.client.model.WorkItemShortModel;

@Data
@AllArgsConstructor
public class WorkItemHistory {
    WorkItemShortModel workItem;
    List<WorkItemModel> oldVersions;
}
