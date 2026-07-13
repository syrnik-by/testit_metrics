package ru.psb.naumen.copy_models;

import lombok.Data;

@Data
public class PMdeadlineTime {
    private String allowanceStart;
    private int elapsedFromOverdue;
    private String deadLineTime;
    private Object allowance;
    private String status;
}
