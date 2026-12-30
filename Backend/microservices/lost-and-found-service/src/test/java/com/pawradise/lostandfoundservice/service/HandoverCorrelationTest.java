package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.dto.RescueRequestResponseDto;
import com.pawradise.lostandfoundservice.dto.VaccinationStatusDto;
import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.HandoverDecision;
import com.pawradise.lostandfoundservice.feignClient.AnimalRescueClient;
import com.pawradise.lostandfoundservice.feignClient.VetCareClient;
import com.pawradise.lostandfoundservice.repository.AnimalMatchRepository;
import com.pawradise.lostandfoundservice.repository.ReportRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HandoverCorrelationTest {
    @Test
    void referralMustBelongToThisReportAndAnimalAndBeResolved() {
        var reports = mock(ReportRepository.class);
        var matches = mock(AnimalMatchRepository.class);
        var vet = mock(VetCareClient.class);
        var rescue = mock(AnimalRescueClient.class);
        var service = new HandoverService(reports, matches, vet, rescue, new AnimalIdentityResolver(matches));
        var report = new FoundReport();
        report.setId(7L);
        report.setAnimalId(12L);
        report.setStatus(CaseStatus.CLAIMED);
        report.setRescueReferralSent(true);
        when(reports.findById(7L)).thenReturn(Optional.of(report));
        when(vet.getVaccinationStatus(12L)).thenReturn(new VaccinationStatusDto(12L, true, List.of()));
        for (var request : List.of(request(8L, 12L, "CLOSED"), request(7L, 13L, "CLOSED"),
                request(7L, 12L, "PENDING"), request(7L, 12L, "DISCARDED"))) {
            when(rescue.getRequests(null)).thenReturn(List.of(request));
            assertThat(service.evaluate(7L).decision()).isEqualTo(HandoverDecision.BLOCKED);
            assertThat(report.getStatus()).isEqualTo(CaseStatus.CLAIMED);
        }
        when(rescue.getRequests(null)).thenReturn(List.of(request(7L, 12L, "CLOSED")));
        assertThat(service.evaluate(7L).decision()).isEqualTo(HandoverDecision.READY);
        assertThat(report.getStatus()).isEqualTo(CaseStatus.RECOVERED);
    }

    private RescueRequestResponseDto request(Long report, Long animal, String status) {
        return new RescueRequestResponseDto(1L, animal, report, "Dog", null, "HIGH", status, null);
    }
}
