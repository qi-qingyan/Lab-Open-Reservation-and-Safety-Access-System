package com.lab.controller;

import com.lab.common.Result;
import com.lab.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        Permission.staff();
        return Result.ok(statsService.overview());
    }

    @GetMapping("/labs")
    public Result<List<Map<String, Object>>> labs() {
        Permission.staff();
        return Result.ok(statsService.labUsage());
    }

    @GetMapping("/trend")
    public Result<List<Map<String, Object>>> trend() {
        Permission.staff();
        return Result.ok(statsService.trend());
    }

    @GetMapping("/hours")
    public Result<List<Map<String, Object>>> hours() {
        Permission.staff();
        return Result.ok(statsService.monthlyHours());
    }
}