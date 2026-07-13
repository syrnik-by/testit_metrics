package ru.psb.naumen.models;

import lombok.Data;

@Data
public class Comment {
    String source;
    String text;
    String UUID;
}
