package com.lab.controller;

import com.lab.service.AuditService;
import com.lab.service.ExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
public class ExportController {

    private final ExportService exportService;
    private final AuditService auditService;

    private ResponseEntity<byte[]> xlsx(byte[] data, String filename) {
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/reservations")
    public ResponseEntity<byte[]> reservations() throws Exception {
        Permission.staff();
        auditService.record("export", "reservations", "导出预约记录");
        return xlsx(exportService.reservations(), "预约记录.xlsx");
    }

    @GetMapping("/usage")
    public ResponseEntity<byte[]> usage() throws Exception {
        Permission.staff();
        auditService.record("export", "usage", "导出使用登记");
        return xlsx(exportService.usage(), "使用登记.xlsx");
    }

    @GetMapping("/users")
    public ResponseEntity<byte[]> users() throws Exception {
        Permission.admin();
        auditService.record("export", "users", "导出用户列表");
        return xlsx(exportService.users(), "用户列表.xlsx");
    }

    @GetMapping("/audit")
    public ResponseEntity<byte[]> audit() throws Exception {
        Permission.admin();
        auditService.record("export", "audit", "导出审计日志");
        return xlsx(exportService.audit(), "审计日志.xlsx");
    }
}