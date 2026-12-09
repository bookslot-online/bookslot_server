package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class ContentReportRequestDto {
    private String hostLabel;
    private String url;
    private String kind;
    private String email;
    private String details;
}
