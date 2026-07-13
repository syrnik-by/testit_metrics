package ru.psb.at_integration;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

@Data
public class ProjectData {
    private String manager;
    private String managerName;
    private List<Project> projects = new ArrayList<Project>();

    @Data
    public static class Project {
        private String projectId;
        private String atAlmProjectUUID;
        private String atLead;
        private String ftAlmProjectUUID;
        private String ftLead;
        private String projectName;
        private String bankProjectNum;
        private int taskCreationMode;
    }
}
