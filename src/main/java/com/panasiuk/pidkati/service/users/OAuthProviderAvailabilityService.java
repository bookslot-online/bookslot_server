package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.users.OAuthProvidersResponseDTO;

public interface OAuthProviderAvailabilityService {

    OAuthProvidersResponseDTO getProviders();
}
