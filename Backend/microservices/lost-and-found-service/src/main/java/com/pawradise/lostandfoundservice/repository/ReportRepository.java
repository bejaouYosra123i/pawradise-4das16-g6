package com.pawradise.lostandfoundservice.repository;

import com.pawradise.lostandfoundservice.entity.Report;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {
    boolean existsByReporterId(String reporterId);
    boolean existsByPhotoUrl(String photoUrl);
    /** bounding box pre-filter for /nearby, the exact distance is computed in Java */
    List<Report> findByLatitudeBetweenAndLongitudeBetween(Double minLat, Double maxLat, Double minLng, Double maxLng);
    Optional<Report> findByAdoptionListingId(Long adoptionListingId);
}
