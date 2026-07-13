package ru.psb.naumen.copy_models;

import java.util.List;
import lombok.Data;

@Data
public class NaumenTaskLinkPost {
    private boolean specRights;
    private String PMtaskState;
    private List<Object> folders;
    private List<String> pSBtaskType;
    private String PMslaveTask;
    private boolean administration;
    private List<Object> PMresolution;
    private Object PMdescription;
    private String title;
    private String stateStartTime;
    private Object number;
    private String PMslaveCode;
    private boolean workDirectory;
    private Object responsible;
    private Object dzo;
    private Object PMdeadline;
    private Object PMjiraId;
    private String state;
    private Object linkProj;
    private String PMlinkTypeMtS;
    private String PMresponsible;
    private String PMmainTask;
    private String linkTolink;
    private String author;
    private Object emolGroup;
    private Object PMrawInfoJira;

    private Object PMeffort;
    private boolean editing;
    private Object linkDzo;
    private Object systemIcon;
    private Object responsibleTeam;

    private boolean removed;
    private List<Object> PMrelease;
    private boolean allEdiating;
    private Object responsibleEmployee;
    private Object PMalternate;
}
