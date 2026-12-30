package com.officespace.controllers;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DemoHealth {
    @GetMapping("/healthz")
    public String health() { return "ok"; }
}
