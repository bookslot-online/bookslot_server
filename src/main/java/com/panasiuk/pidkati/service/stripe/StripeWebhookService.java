package com.panasiuk.pidkati.service.stripe;

import com.stripe.model.Event;
import jakarta.validation.constraints.NotNull;

public interface StripeWebhookService {

    void handleEvent(@NotNull Event event);
}
