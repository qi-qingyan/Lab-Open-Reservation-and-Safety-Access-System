package com.lab.controller;

import com.lab.common.Result;
import com.lab.entity.AuditLog;
import com.lab.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    public Result<List<AuditLog>> list(@RequestParam(defaultValue = "100") int limit,
                                       @RequestParam(required = false) String action) {
        Permission.admin();
        return Result.ok(auditService.list(limit, action));
    }
}