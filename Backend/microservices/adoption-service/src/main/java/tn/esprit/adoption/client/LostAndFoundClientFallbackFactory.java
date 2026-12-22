package tn.esprit.adoption.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.adoption.dto.ClaimDto;
import tn.esprit.adoption.dto.ReportDto;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class LostAndFoundClientFallbackFactory implements FallbackFactory<LostAndFoundClient> {

    @Override
    public LostAndFoundClient create(Throwable cause) {
        log.warn("lost-and-found-service indisponible : {}", cause.getMessage());
        return new LostAndFoundClient() {

            // Lectures : dégradation douce (null / liste vide)
            @Override
            public ReportDto getFoundReport(Long id) { return null; }

            @Override
            public List<ReportDto> getAllReports() { return List.of(); }

            // Contrôles et écritures : on remonte une erreur 503
            @Override
            public List<ClaimDto> getClaims(Long reportId) { throw indisponible(); }

            @Override
            public ReportDto updateReportStatus(Long id, Map<String, String> body) { throw indisponible(); }

            private ResponseStatusException indisponible() {
                return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "lost-and-found-service indisponible", cause);
            }
        };
    }
}