package com.pawradise.lostandfoundservice.security;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Adds identity/token headers to RabbitMQ messages published by the Lost & Found service:
 * Authorization (Bearer user token, or service-account token when there is no user),
 * X-User-Id (JWT sub) and X-User-Name (JWT preferred_username).
 */
@Component
public class SecurityHeaderMessagePostProcessor implements MessagePostProcessor {

    private final KeycloakTokenProvider tokenProvider;

    public SecurityHeaderMessagePostProcessor(KeycloakTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    public Message postProcessMessage(Message message) throws AmqpException {
        MessageProperties properties = message.getMessageProperties();

        tokenProvider.authorizationHeader()
                .ifPresent(header -> properties.setHeader(KeycloakTokenProvider.AUTHORIZATION_HEADER, header));

        Jwt userJwt = tokenProvider.currentUserJwt().orElse(null);
        if (userJwt != null) {
            properties.setHeader(KeycloakTokenProvider.USER_ID_HEADER, userJwt.getSubject());
            String username = userJwt.getClaimAsString("preferred_username");
            if (username != null) {
                properties.setHeader(KeycloakTokenProvider.USER_NAME_HEADER, username);
            }
        } else {
            properties.setHeader(KeycloakTokenProvider.USER_ID_HEADER, KeycloakTokenProvider.SERVICE_PRINCIPAL);
            properties.setHeader(KeycloakTokenProvider.USER_NAME_HEADER, KeycloakTokenProvider.SERVICE_PRINCIPAL);
        }
        return message;
    }
}
