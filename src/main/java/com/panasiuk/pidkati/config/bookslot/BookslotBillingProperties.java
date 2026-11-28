package com.panasiuk.pidkati.config.bookslot;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "bookslot.billing")
public class BookslotBillingProperties {

    private int trialDays = 14;
    private int pastDueGraceDays = 7;
    private Map<String, String> priceIds = new LinkedHashMap<>();
}
