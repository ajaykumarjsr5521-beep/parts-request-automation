package com.partsautomation.web;

import com.partsautomation.model.RequestStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class Dtos {
    private Dtos() {}

    public record NewRequest(
            @NotBlank String partNumber,
            String description,
            @Min(1) int quantity,
            @NotNull @DecimalMin("0.01") BigDecimal unitPrice,
            String supplier,
            @NotBlank String site,
            String source) {}

    public record ReviewDecision(@NotNull RequestStatus status, @NotBlank String reviewer, String comment) {}

    public record PartCount(String partNumber, long quantity) {}

    public record DashboardSummary(
            long totalRequests,
            double automationRatePercent,
            Map<String, Long> byStatus,
            Map<String, BigDecimal> spendBySite,
            List<PartCount> topParts) {}
}
