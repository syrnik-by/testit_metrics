package ru.psb.naumen.copy_models;

import java.util.List;
import lombok.Data;

@Data
public class NaumenTaskLinkGet {
    private boolean specRights;
    private String gMdateDecision;
    private String pMtaskState;
    private List<Object> folders;
    private List<NaumenCodeItem> pSBtaskType;
    private NaumenSimpleItem pMslaveTask;
    private String metaClass;
    private boolean administration;
    private List<Object> pMresolution;
    private Object pMdescription;
    private String title;
    private String stateStartTime;
    private Object number;
    private String pMslaveCode;
    private boolean workDirectory;
    private Object responsible;
    private Object dzo;
    private Object pMdeadline;
    private Object pMjiraId;
    private String state;
    private Object linkProj;
    private NaumenCodeItem pMlinkTypeMtS;
    private NaumenSimpleItem pMresponsible;
    private String uUID;
    private NaumenSimpleItem pMmainTask;
    private NaumenSimpleItem linkTolink;
    private String lastModifiedDate;
    private NaumenSimpleItem author;
    private Object emolGroup;
    private Object pMrawInfoJira;
    private String creationDate;
    private Object pMeffort;
    private boolean editing;
    private Object linkDzo;
    private Object systemIcon;
    private Object responsibleTeam;
    private Object removalDate;
    private boolean removed;
    private List<Object> pMrelease;
    private boolean allEdiating;
    private Object responsibleStartTime;
    private Object responsibleEmployee;
    private Object pMalternate;
}
