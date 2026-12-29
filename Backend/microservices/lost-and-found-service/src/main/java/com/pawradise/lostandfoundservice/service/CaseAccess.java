package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.Report;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

final class CaseAccess {
    private CaseAccess() {}

    static String subject() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt && auth.isAuthenticated()) {
            String subject = jwt.getToken().getSubject();
            if (subject != null && !subject.isBlank()) return subject;
        }
        throw new AccessDeniedException("An authenticated subject is required");
    }

    static boolean staff() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    static void owner(String id) {
        if (!staff() && !subject().equals(id)) throw new AccessDeniedException("Owner or staff required");
    }

    static void active(Report report) {
        if (report.isFinished()) throw new IllegalStateException("This case is already finished");
    }

    static void manage(Report report) {
        owner(report.getReporterId());
        active(report);
    }

    static void initialize(Report report) {
        report.setReporterId(subject());
        report.setClosureReason(null);
        report.setClosureNote(null);
        report.setAdoptionListingId(null);
    }
}
