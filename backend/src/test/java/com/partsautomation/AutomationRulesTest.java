package com.partsautomation;

import static org.assertj.core.api.Assertions.assertThat;

import com.partsautomation.model.PartRequest;
import com.partsautomation.model.RequestStatus;
import com.partsautomation.service.AutomationRules;
import com.partsautomation.service.Catalog;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AutomationRulesTest {

    private AutomationRules rules;

    @BeforeEach
    void setUp() throws Exception {
        rules = new AutomationRules(new Catalog(), new BigDecimal("50000"), new BigDecimal("0.10"));
    }

    private PartRequest request(String part, int qty, String price) {
        var r = new PartRequest();
        r.setPartNumber(part);
        r.setQuantity(qty);
        r.setUnitPrice(new BigDecimal(price));
        r.setSite("Chennai");
        return r;
    }

    @Test
    void routineCatalogRequestIsAutoApproved() {
        var decision = rules.decide(request("GT-FLT-3002", 10, "1450.00"));
        assertThat(decision.status()).isEqualTo(RequestStatus.AUTO_APPROVED);
        assertThat(decision.reasons()).isEmpty();
    }

    @Test
    void priceWithinTenPercentIsAllowed() {
        assertThat(rules.decide(request("GT-FLT-3002", 1, "1595.00")).status()).isEqualTo(RequestStatus.AUTO_APPROVED);
    }

    @Test
    void unknownPartNeedsReview() {
        var decision = rules.decide(request("XX-0000", 1, "100.00"));
        assertThat(decision.status()).isEqualTo(RequestStatus.NEEDS_REVIEW);
        assertThat(decision.reasons()).anyMatch(r -> r.contains("not in the approved catalog"));
    }

    @Test
    void overpricedPartNeedsReview() {
        var decision = rules.decide(request("GT-FLT-3002", 1, "1600.00"));
        assertThat(decision.reasons()).anyMatch(r -> r.contains("above catalog price"));
    }

    @Test
    void quantityAboveLimitNeedsReview() {
        var decision = rules.decide(request("GR-RLY-6120", 3, "41000.00"));
        assertThat(decision.reasons()).anyMatch(r -> r.contains("Quantity 3"));
    }

    @Test
    void totalAboveLimitNeedsReviewAndListsEveryReason() {
        var decision = rules.decide(request("GR-RLY-6120", 3, "50000.00"));
        assertThat(decision.status()).isEqualTo(RequestStatus.NEEDS_REVIEW);
        assertThat(decision.reasons()).hasSize(3);
    }
}
