package ru.psb.naumen.copy_models;

import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class NaumenCodeItem extends NaumenSimpleItem {
    private String code;
}
