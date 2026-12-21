package com.partsautomation.service;

import com.partsautomation.model.PartRequest;
import com.partsautomation.model.RequestStatus;
import com.partsautomation.repo.PartRequestRepository;
import com.partsautomation.web.Dtos.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PartRequestService {

    private final PartRequestRepository repository;
    private final AutomationRules rules;

    public PartRequestService(PartRequestRepository repository, AutomationRules rules) {
        this.repository = repository;
        this.rules = rules;
    }

    @Transactional
    public PartRequest create(NewRequest input) {
        var request = new PartRequest();
        request.setPartNumber(input.partNumber().trim().toUpperCase(Locale.ROOT));
        request.setDescription(input.description());
        request.setQuantity(input.quantity());
        request.setUnitPrice(input.unitPrice());
        request.setSupplier(input.supplier());
        request.setSite(input.site());
        request.setSource(input.source() == null ? "form" : input.source());
        var decision = rules.decide(request);
        request.setStatus(decision.status());
        request.setDecisionNote(decision.reasons().isEmpty()
                ? "All automation rules passed"
                : String.join("; ", decision.reasons()));
        return repository.save(request);
    }

    @Transactional
    public List<PartRequest> createAll(List<NewRequest> inputs) {
        return inputs.stream().map(this::create).toList();
    }

    public List<PartRequest> list(Optional<RequestStatus> status) {
        return status.map(repository::findByStatusOrderByCreatedAtDesc)
                .orElseGet(repository::findAllByOrderByCreatedAtDesc);
    }

    /** A reviewer approves or rejects a held request. Automatic decisions cannot be changed here. */
    @Transactional
    public PartRequest review(long id, ReviewDecision decision) {
        var request = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Request " + id + " not found"));
        if (request.getStatus() != RequestStatus.NEEDS_REVIEW) {
            throw new IllegalStateException("Request " + id + " is " + request.getStatus() + ", not waiting for review");
        }
        if (decision.status() != RequestStatus.APPROVED && decision.status() != RequestStatus.REJECTED) {
            throw new IllegalArgumentException("A review can only approve or reject");
        }
        if (decision.status() == RequestStatus.REJECTED && (decision.comment() == null || decision.comment().isBlank())) {
            throw new IllegalArgumentException("Rejecting needs a comment");
        }
        request.setStatus(decision.status());
        request.setDecisionNote(decision.reviewer() + ": " + (decision.comment() == null ? "" : decision.comment()));
        return request;
    }

    public DashboardSummary summary() {
        var all = repository.findAll();
        Map<String, Long> byStatus = new TreeMap<>();
        for (var s : RequestStatus.values()) byStatus.put(s.name(), 0L);
        all.forEach(r -> byStatus.merge(r.getStatus().name(), 1L, Long::sum));

        Map<String, BigDecimal> spendBySite = all.stream()
                .filter(r -> r.getStatus() != RequestStatus.REJECTED)
                .collect(Collectors.groupingBy(PartRequest::getSite, TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, PartRequest::getTotal, BigDecimal::add)));

        List<PartCount> topParts = all.stream()
                .collect(Collectors.groupingBy(PartRequest::getPartNumber, Collectors.summingLong(PartRequest::getQuantity)))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(5)
                .map(e -> new PartCount(e.getKey(), e.getValue()))
                .toList();

        long automated = byStatus.get(RequestStatus.AUTO_APPROVED.name());
        double automationRate = all.isEmpty() ? 0.0 : Math.round(1000.0 * automated / all.size()) / 10.0;
        return new DashboardSummary(all.size(), automationRate, byStatus, spendBySite, topParts);
    }
}
