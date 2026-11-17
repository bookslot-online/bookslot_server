package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.ShopAnalyticsStaffDTO;
import com.panasiuk.pidkati.dto.shop.ShopAnalyticsSummaryDTO;
import com.panasiuk.pidkati.service.shop.ShopAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/analytics")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ANALYST','ADMIN','SUPERADMIN')")
public class ShopAnalyticsRestController {

    private final ShopAnalyticsService shopAnalyticsService;

    @GetMapping("/summary")
    public ShopAnalyticsSummaryDTO summary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String staffLogin) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("'to' must be on or after 'from'");
        }
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay().minusNanos(1);
        return shopAnalyticsService.summary(start, end, normalizeStaffLogin(staffLogin));
    }

    @GetMapping("/staff")
    public List<ShopAnalyticsStaffDTO> staff() {
        return shopAnalyticsService.listStaff();
    }

    private static String normalizeStaffLogin(String staffLogin) {
        if (staffLogin == null) {
            return null;
        }
        String trimmed = staffLogin.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
