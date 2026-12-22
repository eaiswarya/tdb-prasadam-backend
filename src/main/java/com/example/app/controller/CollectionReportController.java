package com.example.app.controller;

import com.example.app.dto.response.DailyCollectionResponse;
import com.example.app.service.CollectionReportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Reports")
public class CollectionReportController {

    private final CollectionReportService reportService;

    public CollectionReportController(CollectionReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/api/temples/{templeId}/reports/daily-collection")
    public DailyCollectionResponse dailyCollection(
            @PathVariable Long templeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.daily(templeId, date);
    }
}
