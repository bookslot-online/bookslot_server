package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class CreateBusyBlockDto {
    private String workspaceId;
    private String startsAt;
    private int durationMinutes;
    private String note;
    /** How many weeks to repeat this block, including the first. 1 = once. */
    private Integer repeatWeeks;
}
