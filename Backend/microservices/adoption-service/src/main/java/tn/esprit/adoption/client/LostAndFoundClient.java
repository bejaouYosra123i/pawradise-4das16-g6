package tn.esprit.adoption.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.adoption.dto.ClaimDto;
import tn.esprit.adoption.dto.ReportDto;

import java.util.List;
import java.util.Map;

@FeignClient(
        name = "lost-and-found-service",
        dismiss404 = true,
        fallbackFactory = LostAndFoundClientFallbackFactory.class
)
public interface LostAndFoundClient {

    @GetMapping("/api/found-reports/{id}")
    ReportDto getFoundReport(@PathVariable("id") Long id);

    @GetMapping("/api/reports")
    List<ReportDto> getAllReports();

    @GetMapping("/api/reports/{reportId}/claims")
    List<ClaimDto> getClaims(@PathVariable("reportId") Long reportId);

    /** Body : {"status":"CLOSED"} */
    @PutMapping("/api/reports/{id}/status")
    ReportDto updateReportStatus(@PathVariable("id") Long id, @RequestBody Map<String, String> body);
}