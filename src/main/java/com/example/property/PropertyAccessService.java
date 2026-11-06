package com.example.property;

import java.time.LocalDate;
import java.util.List;

public final class PropertyAccessService {
    public enum Decision { CLEAR, REVIEW_REQUIRED }
    public record MaintenanceRequest(String id, boolean open) {}
    public record TenantDocument(String id, boolean present) {}
    public record InspectionReminder(String id, LocalDate dueOn) {}

    public Decision assess(List<MaintenanceRequest> requests, List<TenantDocument> documents, List<InspectionReminder> reminders, LocalDate today) {
        boolean openRequest = requests.stream().anyMatch(MaintenanceRequest::open);
        boolean missingDocument = documents.stream().anyMatch(document -> !document.present());
        boolean overdueInspection = reminders.stream().anyMatch(reminder -> reminder.dueOn().isBefore(today));
        return openRequest || missingDocument || overdueInspection ? Decision.REVIEW_REQUIRED : Decision.CLEAR;
    }
}
