package ru.psb.testit.metrics.models;

import lombok.Data;

@Data
public class ProviderInfo {
    String id;
    boolean isIsDefault;
    String name;
    String providerTypeOption;
}
