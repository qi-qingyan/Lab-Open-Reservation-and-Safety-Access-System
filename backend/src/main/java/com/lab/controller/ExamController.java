package com.lab.controller;

import com.lab.common.Result;
import com.lab.dto.ExamSubmitRequest;
import com.lab.entity.ExamQuestion;
import com.lab.entity.ExamRecord;
import com.lab.security.UserContext;
import com.lab.service.ExamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exam")
@RequiredArgsConstructor
public class ExamController {

    private final ExamService examService;

    @GetMapping("/questions")
    public Result<List<ExamQuestion>> questions() {
        UserContext.require();
        return Result.ok(examService.questions());
    }

    @PostMapping("/submit")
    public Result<Map<String, Object>> submit(@Valid @RequestBody ExamSubmitRequest req) {
        var user = UserContext.require();
        return Result.ok(examService.submit(user.id(), req));
    }

    @GetMapping("/records")
    public Result<List<ExamRecord>> records() {
        var user = UserContext.require();
        return Result.ok(examService.records(user.id()));
    }
}