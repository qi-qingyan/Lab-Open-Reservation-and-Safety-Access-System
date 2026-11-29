package com.lab.controller;

import com.lab.common.Result;
import com.lab.dto.FaultRequest;
import com.lab.entity.FaultReport;
import com.lab.security.UserContext;
import com.lab.service.FaultService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/faults")
@RequiredArgsConstructor
public class FaultController {

    private final FaultService faultService;

    @PostMapping
    public Result<FaultReport> create(@Valid @RequestBody FaultRequest req) {
        var u = UserContext.require();
        return Result.ok(faultService.create(u.id(), req));
    }

    @GetMapping
    public Result<List<FaultReport>> list(@RequestParam(required = false) String status) {
        var u = UserContext.require();
        if (!"STUDENT".equals(u.role()) && (status == null || status.isBlank())) {
            return Result.ok(faultService.list(null));
        }
        return Result.ok(faultService.list(status));
    }

    @PostMapping("/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Permission.staff();
        faultService.handle(id, body.getOrDefault("status", "FIXED"), body.getOrDefault("note", ""));
        return Result.ok();
    }
}