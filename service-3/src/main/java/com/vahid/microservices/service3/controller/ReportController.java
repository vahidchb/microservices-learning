package com.vahid.microservices.service3.controller;

import com.vahid.microservices.service3.model.Report;
import com.vahid.microservices.service3.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// REST API سرویس ۳
// GET /report : گزارش کامل — پیام‌های سرویس ۱ + آمار سرویس ۲ + inSync
@RestController
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/report")
    public Report getReport() {
        return reportService.buildReport();
    }
}
