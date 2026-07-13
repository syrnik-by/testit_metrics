package ru.psb.at_integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import jdk.jfr.Description;
import lombok.Data;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
public class AtNaumenTaskModel {
    String UUID, title, PMsubject, state, PMcode;

    List<String> center;
    String PMfunctionNDM;
    String GMdescription;
    List<String> PMlinkedProj;
    String PMheadProj;

    @Description("[ПСБ] Система")
    String PMsystem;

    @Description("[jira] Проект банка (ИЗ)")
    @JsonProperty("atr20882")
    String bankProject;

    String PMprocess;
    String PMpriority;
    String PMparent;
    String PMdriverComp;
    String responsible;
    String PMreporterJira;
    String responsibleEmployee;

    String PMpsbTasktype;
    List<String> PMcomponents;
    List<String> PMtags;
    List<String> PMfixRelease;
    // List<String> linkPmLinks;
    List<String> PMlinkedTasks;
    List<String> GMsubscribers;
}
