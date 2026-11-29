package com.lab.controller;

import com.lab.common.Result;
import com.lab.dto.CheckinRequest;
import com.lab.entity.UsageRecord;
import com.lab.security.CurrentUser;
import com.lab.security.UserContext;
import com.lab.service.UsageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/usage")
@RequiredArgsConstructor
public class UsageController {

    private final UsageService usageService;

    @PostMapping("/checkin")
    public Result<Map<String, Object>> checkin(@Valid @RequestBody CheckinRequest req) {
        CurrentUser u = UserContext.require();
        UsageRecord r = usageService.checkin(req.getReservationId(), u);
        return Result.ok(Map.of("id", r.getId(), "checkinAt", r.getCheckinAt()));
    }

    @PostMapping("/checkout")
    public Result<Map<String, Object>> checkout(@Valid @RequestBody CheckinRequest req) {
        CurrentUser u = UserContext.require();
        UsageRecord r = usageService.checkout(req.getReservationId(), u);
        return Result.ok(Map.of(
                "minutes", r.getMinutes() == null ? 0 : r.getMinutes(),
                "overtime", r.getOvertime() != null && r.getOvertime() == 1));
    }

    @GetMapping("/mine")
    public Result<List<UsageRecord>> mine() {
        CurrentUser u = UserContext.require();
        return Result.ok(usageService.mine(u.id()));
    }
}