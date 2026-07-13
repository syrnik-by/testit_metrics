package ru.psb.testit.metrics.helpers;

import java.util.List;
import java.util.stream.Collectors;
import ru.psb.testit.client.model.*;

// TODO del after testit update to 4.3
public class WorkItemConverter {
    public static WorkItemPutModel workItemModelToWorkItemPutModel(WorkItemModel workItemModel) {
        WorkItemPutModel workItemPutModel = new WorkItemPutModel();
        workItemPutModel.setAttachments(attachmentModelToAttachmentPutModel(workItemModel.getAttachments()));
        workItemPutModel.setDescription(workItemModel.getDescription());
        workItemPutModel.setIterations(iterationModelToIterationPutModel(workItemModel.getIterations()));
        workItemPutModel.setId(workItemModel.getId());
        workItemPutModel.setAttributes(workItemModel.getAttributes());
        workItemPutModel.setAutoTests(autoTestModelToAutoTestIdModel(workItemModel.getAutoTests()));
        workItemPutModel.setDuration(workItemModel.getDuration());
        workItemPutModel.setLinks(linkModelToLinkPutModel(workItemModel.getLinks()));
        workItemPutModel.setName(workItemModel.getName());
        workItemPutModel.setPostconditionSteps(stepModelToStepPutModel(workItemModel.getPostconditionSteps()));
        workItemPutModel.setPreconditionSteps(stepModelToStepPutModel(workItemModel.getPreconditionSteps()));
        workItemPutModel.setPriority(workItemModel.getPriority());
        workItemPutModel.setSectionId(workItemModel.getSectionId());
        workItemPutModel.setState(workItemModel.getState());
        workItemPutModel.setSteps(stepModelToStepPutModel(workItemModel.getSteps()));
        workItemPutModel.setTags(workItemModel.getTags());
        return workItemPutModel;
    }

    public static List<StepPutModel> stepModelToStepPutModel(List<StepModel> stepModel) {
        return stepModel.stream()
                .map(model -> {
                    StepPutModel stepPutModel = new StepPutModel();
                    stepPutModel.setId(model.getId());
                    stepPutModel.setAction(model.getAction());
                    stepPutModel.setComments(model.getComments());
                    stepPutModel.setExpected(model.getExpected());
                    stepPutModel.setWorkItemId(model.getWorkItemId());
                    return stepPutModel;
                })
                .collect(Collectors.toList());
    }

    public static List<LinkPutModel> linkModelToLinkPutModel(List<LinkModel> linkModel) {
        return linkModel.stream()
                .map(model -> {
                    LinkPutModel linkPutModel = new LinkPutModel();
                    linkPutModel.setDescription(model.getDescription());
                    linkPutModel.setId(model.getId());
                    linkPutModel.setTitle(model.getTitle());
                    linkPutModel.setUrl(model.getUrl());
                    linkPutModel.setHasInfo(model.getHasInfo());
                    LinkType type = model.getType();
                    if (type == null) {
                        linkPutModel.setType(null);
                    } else {
                        linkPutModel.setType(LinkType.fromValue(model.getType().getValue()));
                    }
                    return linkPutModel;
                })
                .collect(Collectors.toList());
    }

    public static List<AutoTestIdModel> autoTestModelToAutoTestIdModel(List<AutoTestModel> autoTestModel) {
        return autoTestModel.stream()
                .map(model -> {
                    AutoTestIdModel autoTestIdModel = new AutoTestIdModel();
                    autoTestIdModel.setId(model.getId());
                    return autoTestIdModel;
                })
                .collect(Collectors.toList());
    }

    public static List<IterationPutModel> iterationModelToIterationPutModel(List<IterationModel> iterationModel) {
        return iterationModel.stream()
                .map(model -> {
                    IterationPutModel iterationPutModel = new IterationPutModel();
                    iterationPutModel.setId(model.getId());
                    iterationPutModel.setParameters(
                            parameterShortModelToParameterIterationModel(model.getParameters()));
                    return iterationPutModel;
                })
                .collect(Collectors.toList());
    }

    public static List<ParameterIterationModel> parameterShortModelToParameterIterationModel(
            List<ParameterShortModel> parameterShortModel) {
        return parameterShortModel.stream()
                .map(model -> {
                    ParameterIterationModel parameterIterationModel = new ParameterIterationModel();
                    parameterIterationModel.setId(model.getId());
                    return parameterIterationModel;
                })
                .collect(Collectors.toList());
    }

    public static List<AttachmentPutModel> attachmentModelToAttachmentPutModel(List<AttachmentModel> attachmentModel) {
        return attachmentModel.stream()
                .map(model -> {
                    AttachmentPutModel attachmentPutModel = new AttachmentPutModel();
                    attachmentPutModel.setId(model.getId());
                    return attachmentPutModel;
                })
                .collect(Collectors.toList());
    }
}
