package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class TreatmentsBatchDto {
    private List<TreatmentAdminDto> treatments = new ArrayList<>();
    private String sourceLocale;
}
