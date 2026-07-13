package ru.psb.testit.metrics.models;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.Data;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.enums.CaseState;

@Data
@AllArgsConstructor
public class WorkItemWithHistory {
    WorkItemShortModel workItem;
    List<WorkItemChangeModel> changeModel;

    public String getAttributesChangesLine(List<CustomAttributeModel> attributes) {

        String lineAttributes = attributes.stream()
                .map(x -> getAttributeChange(x))
                .filter(x -> !x.isEmpty())
                .collect(Collectors.joining("; "));

        String lineAutomation = getAutomationChange();

        return lineAttributes + " " + lineAutomation;
    }

    private String getAttributeChange(CustomAttributeModel attribute) {
        var attrModelNewOpt = changeModel.stream()
                .filter(x -> x.getWorkItemChangedFields().getAttributes() != null)
                .filter(x -> x.getWorkItemChangedFields()
                                .getAttributes()
                                .get(attribute.getId().toString())
                        != null)
                .findFirst();

        WorkItemChangedAttributeViewModel attrModelNew = attrModelNewOpt
                .map(workItemChangeModel -> workItemChangeModel
                        .getWorkItemChangedFields()
                        .getAttributes()
                        .get(attribute.getId().toString()))
                .orElse(null);

        var attrModelOldOpt = changeModel.stream()
                .filter(x -> x.getWorkItemChangedFields().getAttributes() != null)
                .filter(x -> x.getWorkItemChangedFields()
                                .getAttributes()
                                .get(attribute.getId().toString())
                        != null)
                .reduce((a, b) -> b);
        String stringHistoryChange = changeModel.stream()
                .filter(x -> x.getWorkItemChangedFields().getAttributes() != null)
                .filter(x -> x.getWorkItemChangedFields()
                                .getAttributes()
                                .get(attribute.getId().toString())
                        != null)
                .map(workItemChangeModel -> workItemChangeModel
                        .getWorkItemChangedFields()
                        .getAttributes()
                        .get(attribute.getId().toString()))
                .map(wiAttr -> Optional.ofNullable(wiAttr.getOldValue())
                        .map(Object::toString)
                        .orElse("Новый ТК"))
                .collect(Collectors.joining("-> "));

        WorkItemChangedAttributeViewModel attrModelOld = attrModelOldOpt
                .map(workItemChangeModel -> workItemChangeModel
                        .getWorkItemChangedFields()
                        .getAttributes()
                        .get(attribute.getId().toString()))
                .orElse(null);

        if (attrModelNew == null || attrModelOld == null) return "";

        String attrName = attribute.getName();
        String changeDate =
                attrModelOldOpt.get().getCreatedDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"));

        String oldValue = "" + // "Было "
                attrModelOld.getOldValue();

        String newValue = "" + // "Стало " +
                attrModelNew.getNewValue();

        String newValuePostFix = stringHistoryChange.endsWith(newValue) ? "" : "->" + newValue;

        return attrName + ": " + stringHistoryChange + newValuePostFix + " " + changeDate;
    }

    private String getAutomationChange() {
        return changeModel.stream()
                .filter(x -> x.getWorkItemChangedFields().getIsAutomated() != null)
                .findFirst()
                .map(WorkItemWithHistory::getAutomationChange)
                .orElse("");
    }

    private static String getAutomationChange(WorkItemChangeModel model) {
        String date = model.getCreatedDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"));

        String newState = CaseState.get(
                        model.getWorkItemChangedFields().getIsAutomated().getNewValue())
                .getName();
        String oldState = CaseState.get(
                        model.getWorkItemChangedFields().getIsAutomated().getOldValue())
                .getName();
        return "; Статус ТК " + date + ": " + oldState + "->" + newState;
    }

    public int countDistinctStepChanges() {
        Set<Integer> distinctChangedSteps = changeModel.stream()
                .filter(x -> x.getWorkItemChangedFields().getSteps() != null)
                .map(x -> countDistinctStepChanges(x.getWorkItemChangedFields().getSteps()))
                .collect(() -> new HashSet<>(Set.of()), Set::addAll, Set::addAll);
        return distinctChangedSteps.size();
    }

    private Set<Integer> countDistinctStepChanges(
            WorkItemStepChangeViewModelArrayWorkItemChangedFieldViewModel oneTimeChange) {
        return oneTimeChange.getNewValue().stream().map(x -> x.getIndex()).collect(Collectors.toSet());
    }
}
