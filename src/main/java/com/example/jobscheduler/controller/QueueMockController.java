package com.example.jobscheduler.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.logging.Logger;

@RestController
public class QueueMockController {

    private static final Logger logger = Logger.getLogger(QueueMockController.class.getName());

    @PostMapping("/queue-mock")
    public ResponseEntity<Void> receiveMessage(@RequestBody Map<String, Object> payload) {
        logger.info("Received message on mock queue: " + payload);
        return ResponseEntity.ok().build();
    }
}
