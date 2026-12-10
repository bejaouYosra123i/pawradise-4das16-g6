package tn.esprit.adoption.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.dto.ClaimDto;
import tn.esprit.adoption.dto.ReportDto;

import java.util.List;

@Slf4j
@Component
public class LostAndFoundClientFallbackFactory implements FallbackFactory<LostAndFoundClient> {

    @Override
    public LostAndFoundClient create(Throwable cause) {
        log.warn("lost-and-found-service indisponible : {}", cause.getMessage());
        return new LostAndFoundClient() {
            @Override
            public ReportDto getFoundReport(Long id) {
                return null;
            }

            @Override
            public List<ReportDto> getAllReports() {
                return List.of();
            }

            @Override
            public List<ClaimDto> getClaims(Long reportId) {
                return List.of();
            }
            @Override
            public ReportDto updateFoundReport(Long id, ReportDto report) {
                return null;
            }
        };
    }
}