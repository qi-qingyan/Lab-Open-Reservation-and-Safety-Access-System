package com.lab.controller;

import com.lab.common.Result;
import com.lab.entity.AccessLog;
import com.lab.service.GateService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 门禁设备接口。设备用 X-Gate-Key 鉴权，不走用户 JWT。
 */
@RestController
@RequestMapping("/api/gate")
@RequiredArgsConstructor
public class GateController {

    private final GateService gateService;

    @PostMapping("/scan")
    public Result<Map<String, Object>> scan(@RequestBody Map<String, String> body,
                                            @RequestHeader(value = "X-Gate-Key", required = false) String key,
                                            @RequestHeader(value = "X-Gate-Name", required = false) String gateName) {
        String permitNo = body.get("permitNo");
        return Result.ok(gateService.scan(permitNo, key, gateName == null ? "GATE-01" : gateName));
    }

    /** 离场刷卡：关闭使用记录、计算机时 */
    @PostMapping("/exit")
    public Result<Map<String, Object>> exit(@RequestBody Map<String, String> body,
                                            @RequestHeader(value = "X-Gate-Key", required = false) String key,
                                            @RequestHeader(value = "X-Gate-Name", required = false) String gateName) {
        return Result.ok(gateService.exit(body.get("permitNo"), key, gateName == null ? "GATE-01" : gateName));
    }

    /** 门禁记录（管理员/教师查看） */
    @GetMapping("/logs")
    public Result<List<AccessLog>> logs(@RequestParam(defaultValue = "50") int limit) {
        Permission.staff();
        return Result.ok(gateService.recentLogs(limit));
    }
}