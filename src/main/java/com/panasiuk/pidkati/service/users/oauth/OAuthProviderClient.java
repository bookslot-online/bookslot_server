package com.panasiuk.pidkati.service.users.oauth;

public interface OAuthProviderClient {

    OAuthProvider getProvider();

    OAuthUserInfo exchangeCodeForUserInfo(String code, String redirectUri, String nonce);
}
