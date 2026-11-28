package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class BillingReturnUrlRequest {
    private String successUrl;
    private String cancelUrl;
    private String returnUrl;
}
