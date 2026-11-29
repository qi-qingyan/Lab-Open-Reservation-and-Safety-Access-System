package com.lab.controller;

import com.lab.common.Result;
import com.lab.dto.ReservationRequest;
import com.lab.entity.Reservation;
import com.lab.security.CurrentUser;
import com.lab.security.UserContext;
import com.lab.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    public Result<Reservation> create(@Valid @RequestBody ReservationRequest req) {
        CurrentUser u = UserContext.require();
        return Result.ok(reservationService.create(u, req));
    }

    @GetMapping
    public Result<List<Reservation>> list(@RequestParam(defaultValue = "mine") String scope) {
        CurrentUser u = UserContext.require();
        return switch (scope) {
            case "mine" -> Result.ok(reservationService.mine(u.id()));
            case "pending" -> {
                Permission.staff();
                yield Result.ok(reservationService.pending());
            }
            case "all" -> {
                Permission.staff();
                yield Result.ok(reservationService.all());
            }
            default -> throw new com.lab.common.BizException(400, "未知的 scope");
        };
    }

    @PostMapping("/{id}/decision")
    public Result<Void> decide(@PathVariable Long id, @RequestBody Map<String, String> body) {
        CurrentUser staff = Permission.staff();
        String action = body.getOrDefault("action", "");
        if (!action.equals("approve") && !action.equals("reject")) {
            throw new com.lab.common.BizException(400, "action 只能是 approve 或 reject");
        }
        reservationService.decide(id, action, staff);
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        CurrentUser u = UserContext.require();
        reservationService.cancel(id, u);
        return Result.ok();
    }
}