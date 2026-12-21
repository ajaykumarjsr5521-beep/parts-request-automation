package com.partsautomation.service;

import com.partsautomation.model.PartRequest;
import com.partsautomation.model.RequestStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Decides whether a request can be approved automatically or needs a person.
 * A request is auto-approved only when every rule passes; otherwise each failed
 * rule is listed so the reviewer sees why it was held.
 */
@Component
public class AutomationRules {

    public record Decision(RequestStatus status, List<String> reasons) {}

    private final Catalog catalog;
    private final BigDecimal autoApproveLimit;
    private final BigDecimal priceTolerance;

    public AutomationRules(Catalog catalog,
                           @Value("${rules.auto-approve-limit:50000}") BigDecimal autoApproveLimit,
                           @Value("${rules.price-tolerance:0.10}") BigDecimal priceTolerance) {
        this.catalog = catalog;
        this.autoApproveLimit = autoApproveLimit;
        this.priceTolerance = priceTolerance;
    }

    public Decision decide(PartRequest request) {
        List<String> reasons = new ArrayList<>();
        var item = catalog.find(request.getPartNumber());
        if (item.isEmpty()) {
            reasons.add("Part number not in the approved catalog");
        } else {
            var catalogItem = item.get();
            BigDecimal ceiling = catalogItem.standardPrice()
                    .multiply(BigDecimal.ONE.add(priceTolerance))
                    .setScale(2, RoundingMode.HALF_UP);
            if (request.getUnitPrice().compareTo(ceiling) > 0) {
                reasons.add("Unit price " + request.getUnitPrice() + " is above catalog price "
                        + catalogItem.standardPrice() + " plus " + priceTolerance.movePointRight(2).stripTrailingZeros().toPlainString() + "%");
            }
            if (request.getQuantity() > catalogItem.maxQuantity()) {
                reasons.add("Quantity " + request.getQuantity() + " is above the limit of " + catalogItem.maxQuantity());
            }
        }
        if (request.getTotal().compareTo(autoApproveLimit) > 0) {
            reasons.add("Total " + request.getTotal() + " is above the auto-approve limit of " + autoApproveLimit);
        }
        return reasons.isEmpty()
                ? new Decision(RequestStatus.AUTO_APPROVED, List.of())
                : new Decision(RequestStatus.NEEDS_REVIEW, reasons);
    }
}
