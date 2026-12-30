package com.pawradise.lostandfoundservice.security;

import com.pawradise.lostandfoundservice.dto.PublicReport;
import com.pawradise.lostandfoundservice.dto.MemberReport;
import com.pawradise.lostandfoundservice.dto.NearbyReport;
import com.pawradise.lostandfoundservice.dto.UrgentLostReport;
import com.pawradise.lostandfoundservice.entity.Report;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.util.List;

public final class ReportViews {
    private ReportViews() {}
    public static Object report(Report report) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt && auth.isAuthenticated()) {
            boolean staff = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            String subject = jwt.getToken().getSubject();
            boolean member = auth.getAuthorities().stream().anyMatch(a -> "ROLE_USER".equals(a.getAuthority()));
            if (staff || (member && subject != null && subject.equals(report.getReporterId()))) return report;
            if (member) return new MemberReport(PublicReport.from(report), report.getAdoptionListingId());
        }
        return PublicReport.from(report);
    }
    public static List<Object> reports(List<? extends Report> reports) {
        return reports.stream().map(ReportViews::report).toList();
    }
    public record NearbyView(Object report, double distanceKm) {}
    public record UrgentView(Object report, long hoursLeft, boolean overdue) {}
    public static NearbyView nearby(NearbyReport row) {
        return new NearbyView(report(row.report()), row.distanceKm());
    }
    public static UrgentView urgent(UrgentLostReport row) {
        return new UrgentView(report(row.report()), row.hoursLeft(), row.overdue());
    }
}
