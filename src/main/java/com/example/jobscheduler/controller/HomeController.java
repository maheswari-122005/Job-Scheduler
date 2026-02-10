package com.example.jobscheduler.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class HomeController {

    @GetMapping("/status")
    public Map<String, String> home() {
        return Map.of(
                "message", "Job Scheduler Application is running",
                "status", "UP");
    }
}
