package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.AnimalMatch;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.enums.MatchStatus;
import com.pawradise.lostandfoundservice.repository.AnimalMatchRepository;
import org.springframework.stereotype.Component;

@Component
public class AnimalIdentityResolver {

    private final AnimalMatchRepository matches;

    public AnimalIdentityResolver(AnimalMatchRepository matches) {
        this.matches = matches;
    }

    public Long resolve(Report report) {
        if (report.getAnimalId() != null) return report.getAnimalId();
        for (AnimalMatch match : matches.findByLostReport_IdOrFoundReport_Id(report.getId(), report.getId())) {
            if (match.getStatus() == MatchStatus.CONFIRMED) {
                Report counterpart = match.getLostReport().getId().equals(report.getId())
                        ? match.getFoundReport() : match.getLostReport();
                if (counterpart.getAnimalId() != null) return counterpart.getAnimalId();
            }
        }
        return null;
    }
}
