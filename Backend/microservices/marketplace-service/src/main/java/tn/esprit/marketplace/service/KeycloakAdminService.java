
package tn.esprit.marketplace.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class KeycloakAdminService {

    @Value("${keycloak.admin.url}")
    private String url;

    @Value("${keycloak.admin.realm}")
    private String realm;

    @Value("${keycloak.admin.client-id}")
    private String clientId;

    @Value("${keycloak.admin.client-secret}")
    private String clientSecret;

    private final RestClient client = RestClient.create();

    private String getAccessToken() {

        if (clientSecret == null || clientSecret.isBlank()) {

            System.err.println(
                    "KEYCLOAK : SECRET NON CONFIGURE");

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Secret Keycloak non configure");
        }

        System.out.println(
                "KEYCLOAK : Recuperation du token technique");

        MultiValueMap<String, String> form =
                new LinkedMultiValueMap<>();

        form.add("grant_type", "client_credentials");

        Map<?, ?> response = client.post()
                .uri(url + "/realms/" + realm
                        + "/protocol/openid-connect/token")
                .headers(h -> h.setBasicAuth(clientId, clientSecret))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);

        if (response == null ||
                !(response.get("access_token") instanceof String token)) {

            throw new IllegalStateException(
                    "Jeton Keycloak absent");
        }

        System.out.println(
                "KEYCLOAK : TOKEN TECHNIQUE OK");

        return token;
    }

    public void assignSellerRole(String userId) {
        updateSellerRole(userId, HttpMethod.POST);
    }

    public void removeSellerRole(String userId) {
        updateSellerRole(userId, HttpMethod.DELETE);
    }

    private void updateSellerRole(String userId, HttpMethod method) {

        String step = "RECUPERATION TOKEN";

        try {

            String token = getAccessToken();

            String base = url + "/admin/realms/" + realm;

            step = "LECTURE ROLE SELLER";

            System.out.println(
                    "KEYCLOAK : Recherche du role SELLER");

            Map<?, ?> role = client.get()
                    .uri(base + "/roles/SELLER")
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(Map.class);

            if (role == null || role.get("id") == null) {

                throw new IllegalStateException(
                        "Role SELLER absent");
            }

            System.out.println(
                    "KEYCLOAK : ROLE SELLER TROUVE");

            step = "MODIFICATION ROLE UTILISATEUR";

            client.method(method)
                    .uri(base + "/users/{userId}/role-mappings/realm",
                            userId)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(role))
                    .retrieve()
                    .toBodilessEntity();

            System.out.println(
                    "KEYCLOAK : SYNCHRONISATION SELLER SUCCESS");

        } catch (RestClientResponseException e) {

            System.err.println(
                    "KEYCLOAK ETAPE : " + step);

            System.err.println(
                    "KEYCLOAK HTTP ERROR : "
                            + e.getStatusCode());

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Erreur API Keycloak");

        } catch (RestClientException | IllegalStateException e) {

            System.err.println(
                    "KEYCLOAK ETAPE : " + step);

            System.err.println(
                    "KEYCLOAK ERROR TYPE : "
                            + e.getClass().getSimpleName());

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de synchroniser le role SELLER");
        }
    }
}
