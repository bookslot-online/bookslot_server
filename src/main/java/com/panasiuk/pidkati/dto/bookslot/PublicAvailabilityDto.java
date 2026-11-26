package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class PublicAvailabilityDto {
    private Map<String, List<PublicSlotDto>> slotsByDate = new LinkedHashMap<>();
}
