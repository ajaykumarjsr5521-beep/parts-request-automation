package com.partsautomation.web;

import com.partsautomation.model.PartRequest;
import com.partsautomation.model.RequestStatus;
import com.partsautomation.service.PartRequestService;
import com.partsautomation.web.Dtos.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PartRequestController {

    private final PartRequestService service;

    public PartRequestController(PartRequestService service) {
        this.service = service;
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public PartRequest create(@Valid @RequestBody NewRequest input) {
        return service.create(input);
    }

    /** Bulk import, used by the Python extractor after it cleans a CSV or reads an image. */
    @PostMapping("/requests/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PartRequest> createBatch(@Valid @RequestBody List<@Valid NewRequest> inputs) {
        return service.createAll(inputs);
    }

    @GetMapping("/requests")
    public List<PartRequest> list(@RequestParam Optional<RequestStatus> status) {
        return service.list(status);
    }

    @PatchMapping("/requests/{id}/review")
    public PartRequest review(@PathVariable long id, @Valid @RequestBody ReviewDecision decision) {
        return service.review(id, decision);
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummary summary() {
        return service.summary();
    }
}
