package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.event.RescueReferralEvent;
import com.pawradise.lostandfoundservice.repository.FoundReportRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FoundReportServiceRescueTest {

    @org.junit.jupiter.api.BeforeEach
    void authenticateReporter() {
        var jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("fixture")
                .header("alg", "RS256").subject("Alice").build();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwt, java.util.List.of()));
    }

    @org.junit.jupiter.api.AfterEach
    void clearAuthentication() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void requestRescuePublishesEventWithFieldsFromFoundReport() {
        FoundReportRepository repository = mock(FoundReportRepository.class);
        ReportCleanup cleanup = mock(ReportCleanup.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        FoundReportService service = new FoundReportService(repository, cleanup, publisher);

        FoundReport report = new FoundReport();
        report.setId(42L);
        report.setInjured(true);
        report.setAnimalType("DOG");
        report.setBreed("Labrador");
        report.setColor("Golden");
        report.setCity("Tunis");
        report.setDescription("Bleeding paw");
        report.setPhotoUrl("/lost-found/api/uploads/photo.jpg");
        report.setReporterId("Alice");
        report.setLatitude(36.8);
        report.setLongitude(10.1);
        report.setFoundDate(LocalDate.of(2026, 12, 26));

        when(repository.findById(42L)).thenReturn(Optional.of(report));
        when(repository.save(any(FoundReport.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDateTime before = LocalDateTime.now();
        service.requestRescue(42L);
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        org.mockito.Mockito.verify(publisher).publishEvent(captor.capture());
        assertThat(captor.getValue()).isInstanceOf(RescueReferralEvent.class);
        RescueReferralEvent event = (RescueReferralEvent) captor.getValue();

        assertThat(event.foundReportId()).isEqualTo(42L);
        assertThat(event.reportId()).isEqualTo(42L);
        assertThat(event.animalType()).isEqualTo("DOG");
        assertThat(event.breed()).isEqualTo("Labrador");
        assertThat(event.color()).isEqualTo("Golden");
        assertThat(event.city()).isEqualTo("Tunis");
        assertThat(event.description()).isEqualTo("Bleeding paw");
        assertThat(event.photoUrl()).isEqualTo("/lost-found/api/uploads/photo.jpg");
        assertThat(event.locationAddress()).isEqualTo("Tunis (36.8, 10.1)");
        assertThat(event.reporterName()).isEqualTo("Alice");
        assertThat(event.injured()).isTrue();
        assertThat(event.requestedAt()).isBetween(before, after);
    }
}
