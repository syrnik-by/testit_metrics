package ru.psb.testit.metrics.models;

import java.util.*;
import lombok.Data;

@Data
public class ManagerProjects {
    String manager;
    List<String> projects;
}
