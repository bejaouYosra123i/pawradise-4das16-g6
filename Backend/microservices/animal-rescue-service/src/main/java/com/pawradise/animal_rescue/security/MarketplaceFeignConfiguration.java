package com.pawradise.animal_rescue.security;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;

@Configuration(proxyBeanMethods = false)
public class MarketplaceFeignConfiguration {

    @Bean
    RequestInterceptor marketplaceAccessTokenInterceptor(OAuth2AuthorizedClientManager authorizedClientManager) {
        return requestTemplate -> {
            if (!"POST".equals(requestTemplate.method())) {
                return;
            }

            OAuth2AuthorizeRequest authorizeRequest = OAuth2AuthorizeRequest
                    .withClientRegistrationId("marketplace-client")
                    .principal("animal-rescue-service")
                    .build();
            OAuth2AuthorizedClient authorizedClient = authorizedClientManager.authorize(authorizeRequest);

            if (authorizedClient == null) {
                throw new IllegalStateException("Impossible d'obtenir un jeton Keycloak pour Marketplace");
            }

            requestTemplate.header(
                    "Authorization",
                    "Bearer " + authorizedClient.getAccessToken().getTokenValue());
        };
    }
}
