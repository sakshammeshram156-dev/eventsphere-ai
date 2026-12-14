package com.eventsphere.controller;

import com.eventsphere.dto.AnalysisDtos.AnalyzeRequest;
import com.eventsphere.model.Event;
import com.eventsphere.model.EventAnalysis;
import com.eventsphere.service.AnalysisService;
import com.eventsphere.service.EventService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events/{id}")
public class AnalysisController {

    private final EventService eventService;
    private final AnalysisService analysisService;

    public AnalysisController(EventService eventService, AnalysisService analysisService) {
        this.eventService = eventService;
        this.analysisService = analysisService;
    }

    @GetMapping("/analysis")
    public EventAnalysis getAnalysis(@PathVariable String id) {
        Event event = eventService.getById(id);
        return analysisService.getOrGenerate(event);
    }

    @PostMapping("/analyze")
    public EventAnalysis analyze(@PathVariable String id,
                                 @RequestBody(required = false) AnalyzeRequest req) {
        Event event = eventService.getById(id);
        return analysisService.analyzeAndSave(event, req != null ? req : new AnalyzeRequest());
    }
}
