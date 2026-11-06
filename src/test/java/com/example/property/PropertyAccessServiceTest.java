package com.example.property;

import java.time.LocalDate;
import java.util.List;

public final class PropertyAccessServiceTest {
    public static void main(String[] args) {
        PropertyAccessService service = new PropertyAccessService();
        PropertyAccessService.Decision result = service.assess(
                List.of(new PropertyAccessService.MaintenanceRequest("mr-7", true)),
                List.of(new PropertyAccessService.TenantDocument("lease", true)),
                List.of(new PropertyAccessService.InspectionReminder("annual", LocalDate.of(2026, 10, 1))),
                LocalDate.of(2026, 10, 24));
        if (result != PropertyAccessService.Decision.REVIEW_REQUIRED) throw new AssertionError(result);
        System.out.println("PASS tenant-42: REVIEW_REQUIRED");
    }
}
