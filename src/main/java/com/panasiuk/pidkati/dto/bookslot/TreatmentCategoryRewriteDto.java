package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class TreatmentCategoryRewriteDto {
    private String workspaceId;
    /** Current group name as shown in admin (any locale value). */
    private String from;
    /** New name; blank ungroups matching services. */
    private String to;
    private String sourceLocale;
    private String retranslatePolicy;
    private Boolean rememberRetranslatePolicy;
    private Boolean forceTranslate;
}
