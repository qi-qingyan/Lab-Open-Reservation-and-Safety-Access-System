package com.lab.config;

import com.lab.entity.Equipment;
import com.lab.entity.ExamQuestion;
import com.lab.entity.Lab;
import com.lab.entity.User;
import com.lab.mapper.EquipmentMapper;
import com.lab.mapper.ExamQuestionMapper;
import com.lab.mapper.LabMapper;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/** 首次启动时写入种子数据（已存在则跳过） */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final LabMapper labMapper;
    private final ExamQuestionMapper questionMapper;
    private final EquipmentMapper equipmentMapper;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public void run(String... args) {
        seedUsers();
        seedLabs();
        seedQuestions();
    }

    private void seedUsers() {
        if (userMapper.selectCount(null) > 0) {
            return;
        }
        createUser("admin", "admin123", "系统管理员", "ADMIN", "实验中心");
        createUser("dept", "dept123", "院系管理员", "DEPT", "人工智能与大数据学院");
        createUser("teacher", "teacher123", "指导教师", "TEACHER", "计算机系");
        createUser("student", "student123", "示范学生", "STUDENT", "计算机应用工程专升本2班");
        log.info("已创建默认账号：admin/admin123 · dept/dept123 · teacher/teacher123 · student/student123");
    }

    private void createUser(String username, String password, String realName, String role, String dept) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(password));
        u.setRealName(realName);
        u.setRole(role);
        u.setDept(dept);
        u.setCreditScore(100);
        u.setStatus(1);
        u.setDeleted(0);
        u.setCreatedAt(LocalDateTime.now());
        userMapper.insert(u);
    }

    private void seedLabs() {
        if (labMapper.selectCount(null) > 0) {
            return;
        }
        Lab a = lab("网络安全实验室", "3F-301", 20, "08:00", "22:00", 3, 1);
        Lab b = lab("网络工程实验室", "3F-302", 24, "08:00", "22:00", 2, 1);
        Lab c = lab("软件工程实验室", "4F-401", 30, "08:00", "22:00", 1, 0);
        Lab d = lab("人工智能实验室", "4F-402", 16, "09:00", "21:00", 2, 1);

        List<Equipment> eqs = List.of(
                equipment(a.getId(), "防火墙实验台", "USG6000V", 4),
                equipment(a.getId(), "攻防靶场服务器", "CTF-Server", 2),
                equipment(b.getId(), "三层交换机", "S5700", 12),
                equipment(b.getId(), "路由器", "AR2220", 12),
                equipment(c.getId(), "开发工作站", "Dell OptiPlex", 30),
                equipment(d.getId(), "GPU 训练服务器", "A100 x4", 2));
        eqs.forEach(equipmentMapper::insert);
    }

    private Lab lab(String name, String location, int capacity, String from, String to, int risk, int needExam) {
        Lab l = new Lab();
        l.setName(name);
        l.setLocation(location);
        l.setCapacity(capacity);
        l.setOpenFrom(from);
        l.setOpenTo(to);
        l.setRiskLevel(risk);
        l.setNeedExam(needExam);
        l.setActive(1);
        l.setDeleted(0);
        labMapper.insert(l);
        return l;
    }

    private Equipment equipment(Long labId, String name, String model, int qty) {
        Equipment e = new Equipment();
        e.setLabId(labId);
        e.setName(name);
        e.setModel(model);
        e.setTotalQty(qty);
        e.setStatus("NORMAL");
        return e;
    }

    private void seedQuestions() {
        if (questionMapper.selectCount(null) > 0) {
            return;
        }
        List<ExamQuestion> qs = List.of(
                q("进入高危实验室前，第一件应该做的事是？",
                        "[{\"key\":\"A\",\"text\":\"直接开机做实验\"},{\"key\":\"B\",\"text\":\"确认已通过安全培训并穿戴防护用品\"},{\"key\":\"C\",\"text\":\"先拍照发朋友圈\"},{\"key\":\"D\",\"text\":\"打开窗户即可\"}]",
                        "B", 3),
                q("发现设备冒烟并伴有焦味，正确做法是？",
                        "[{\"key\":\"A\",\"text\":\"用水浇灭\"},{\"key\":\"B\",\"text\":\"继续观察\"},{\"key\":\"C\",\"text\":\"立即切断电源并报告管理员\"},{\"key\":\"D\",\"text\":\"直接离开\"}]",
                        "C", 3),
                q("多人同时使用同一台实验台，应如何安排？",
                        "[{\"key\":\"A\",\"text\":\"谁先到谁独占\"},{\"key\":\"B\",\"text\":\"按预约时段与人数上限使用\"},{\"key\":\"C\",\"text\":\"随便挤\"},{\"key\":\"D\",\"text\":\"找管理员换设备\"}]",
                        "B", 2),
                q("实验结束后设备应如何处理？",
                        "[{\"key\":\"A\",\"text\":\"保持开机方便下次\"},{\"key\":\"B\",\"text\":\"按规程断电、复位并登记\"},{\"key\":\"C\",\"text\":\"直接离开\"},{\"key\":\"D\",\"text\":\"留给下一个人\"}]",
                        "B", 2),
                q("未经授权把实验室账号借给他人使用，属于？",
                        "[{\"key\":\"A\",\"text\":\"正常协作\"},{\"key\":\"B\",\"text\":\"违规行为，可能被取消预约资格\"},{\"key\":\"C\",\"text\":\"没关系\"},{\"key\":\"D\",\"text\":\"管理员才管\"}]",
                        "B", 3),
                q("预约后无法到场，正确做法是？",
                        "[{\"key\":\"A\",\"text\":\"不管它\"},{\"key\":\"B\",\"text\":\"提前取消预约，避免爽约扣分\"},{\"key\":\"C\",\"text\":\"让同学代刷\"},{\"key\":\"D\",\"text\":\"到点再说\"}]",
                        "B", 2));
        qs.forEach(questionMapper::insert);
    }

    private ExamQuestion q(String question, String options, String answer, int risk) {
        ExamQuestion e = new ExamQuestion();
        e.setQuestion(question);
        e.setOptions(options);
        e.setAnswer(answer);
        e.setRiskLevel(risk);
        return e;
    }
}