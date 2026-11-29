package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.dto.ExamSubmitRequest;
import com.lab.entity.AccessPermit;
import com.lab.entity.ExamQuestion;
import com.lab.entity.ExamRecord;
import com.lab.entity.Lab;
import com.lab.mapper.ExamQuestionMapper;
import com.lab.mapper.ExamRecordMapper;
import com.lab.mapper.LabMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExamService {

    private final ExamQuestionMapper questionMapper;
    private final ExamRecordMapper recordMapper;
    private final LabMapper labMapper;
    private final PermitService permitService;

    public List<ExamQuestion> questions() {
        return questionMapper.selectList(new LambdaQueryWrapper<ExamQuestion>().orderByAsc(ExamQuestion::getId));
    }

    /** 提交答卷：≥80 分通过，通过后签发准入凭证 */
    @Transactional
    public Map<String, Object> submit(Long userId, ExamSubmitRequest req) {
        Lab lab = labMapper.selectById(req.getLabId());
        if (lab == null) {
            throw new BizException(404, "实验室不存在");
        }
        List<ExamQuestion> questions = questions();
        if (questions.isEmpty()) {
            throw new BizException(500, "题库为空");
        }
        Map<String, String> answers = req.getAnswers() == null ? Map.of() : req.getAnswers();
        int correct = 0;
        for (ExamQuestion q : questions) {
            String got = answers.get(String.valueOf(q.getId()));
            if (got != null && got.equalsIgnoreCase(q.getAnswer())) {
                correct++;
            }
        }
        int score = Math.round(correct * 100f / questions.size());
        boolean passed = score >= 80;

        ExamRecord record = new ExamRecord();
        record.setUserId(userId);
        record.setLabId(req.getLabId());
        record.setScore(score);
        record.setPassed(passed ? 1 : 0);
        record.setCreatedAt(LocalDateTime.now());
        recordMapper.insert(record);

        Map<String, Object> result = new HashMap<>();
        result.put("score", score);
        result.put("passed", passed);
        result.put("correct", correct);
        result.put("total", questions.size());
        if (passed) {
            AccessPermit permit = permitService.issue(userId, req.getLabId());
            result.put("permitNo", permit.getPermitNo());
            result.put("permitExpireAt", permit.getExpireAt());
        }
        return result;
    }

    public List<ExamRecord> records(Long userId) {
        return recordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getUserId, userId)
                .orderByDesc(ExamRecord::getId)
                .last("limit 20"));
    }
}