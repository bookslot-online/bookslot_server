package com.panasiuk.pidkati.dto.admin;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class AdminFieldSpec {

    private String name;
    private String label;
    private String type;
    private boolean required;
    private boolean primary;
    private boolean readOnly;
    private boolean longStringFeature;
    private boolean hidden;
    private List<String> enumOptions;
    private Long min;               // optional constraints
    private Long max;               // optional constraints

}