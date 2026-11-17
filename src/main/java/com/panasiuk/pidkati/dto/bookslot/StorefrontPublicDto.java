package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class StorefrontPublicDto {
    private WorkspacePublicDto workspace;
    private List<TreatmentPublicDto> treatments = new ArrayList<>();
    private List<PortfolioAssetPublicDto> portfolio = new ArrayList<>();
    private Integer bookingLeadDays;
}