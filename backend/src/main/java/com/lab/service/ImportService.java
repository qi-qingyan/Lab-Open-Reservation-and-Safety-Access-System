package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 批量导入学生 / 教师账号（Excel）。
 * 表头按名称识别，支持中英文别名；逐行校验，失败行给出原因，成功的正常入库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportService {

    private static final Pattern USERNAME_RE = Pattern.compile("^[A-Za-z0-9_]{3,32}$");
    private static final String DEFAULT_PASSWORD = "123456";
    private static final int MAX_ROWS = 1000;

    /** 表头别名 → 字段 */
    private static final Map<String, String> HEADER_ALIAS = new LinkedHashMap<>() {{
        // 用户名
        put("用户名", "username");
        put("账号", "username");
        put("学号", "username");
        put("username", "username");
        // 姓名
        put("姓名", "realName");
        put("名字", "realName");
        put("name", "realName");
        put("realname", "realName");
        // 院系班级
        put("院系班级", "dept");
        put("班级", "dept");
        put("院系", "dept");
        put("专业班级", "dept");
        put("dept", "dept");
        // 角色
        put("角色", "role");
        put("身份", "role");
        put("role", "role");
        // 密码
        put("密码", "password");
        put("初始密码", "password");
        put("password", "password");
    }};

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** 下载导入模板 */
    public byte[] template() {
        try (Workbook wb = new XSSFWorkbook(); var out = new java.io.ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("学生名单");
            String[] headers = {"用户名", "姓名", "院系班级", "角色", "密码"};

            CellStyle head = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            head.setFont(font);
            head.setFillForegroundColor(IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row row0 = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell c = row0.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(head);
                sheet.setColumnWidth(i, 18 * 256);
            }

            // 示例行
            String[][] samples = {
                    {"202541050101", "王小明", "计算机应用工程专升本2班", "学生", "123456"},
                    {"zhangsan", "张三", "网络工程1班", "学生", ""},
            };
            for (int r = 0; r < samples.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < samples[r].length; c++) {
                    row.createCell(c).setCellValue(samples[r][c]);
                }
            }

            // 说明
            Row note = sheet.createRow(samples.length + 2);
            Cell nc = note.createCell(0);
            nc.setCellValue("说明：用户名 3~32 位字母数字下划线；角色填「学生」或「教师」，留空默认学生；"
                    + "密码留空默认 123456；院系班级可留空，之后在用户管理里批量设置。");
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException(500, "模板生成失败：" + e.getMessage());
        }
    }

    /** 解析并导入 */
    @Transactional
    public Map<String, Object> importUsers(MultipartFile file, String defaultRole) {
        return importUsers(file, defaultRole, null);
    }

    /** @param forceDept 非空时强制把导入的学生归到该班级（教师导入时使用） */
    public Map<String, Object> importUsers(MultipartFile file, String defaultRole, String forceDept) {
        if (file == null || file.isEmpty()) {
            throw new BizException(400, "请上传 Excel 文件");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".xlsx") && !name.endsWith(".xls")) {
            throw new BizException(400, "仅支持 .xlsx 或 .xls 文件");
        }

        List<Map<String, Object>> errors = new ArrayList<>();
        List<User> toInsert = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int total = 0;
        int success = 0;

        try (InputStream in = file.getInputStream();
             Workbook wb = WorkbookFactory.create(in)) {

            Sheet sheet = wb.getSheetAt(0);
            if (sheet == null || sheet.getLastRowNum() < 1) {
                throw new BizException(400, "表格为空（至少要有表头 + 一行数据）");
            }

            // 表头解析
            Row headerRow = sheet.getRow(0);
            Map<Integer, String> colMap = new HashMap<>();
            for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                String h = cellText(headerRow.getCell(c));
                if (h == null || h.isBlank()) {
                    continue;
                }
                String key = HEADER_ALIAS.get(h.trim().toLowerCase());
                if (key == null) {
                    key = HEADER_ALIAS.get(h.trim());
                }
                if (key != null) {
                    colMap.put(c, key);
                }
            }
            if (!colMap.containsValue("username") || !colMap.containsValue("realName")) {
                throw new BizException(400, "表头缺少「用户名」或「姓名」列，请先下载模板");
            }

            int last = Math.min(sheet.getLastRowNum(), MAX_ROWS);
            for (int r = 1; r <= last; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                Map<String, String> data = new HashMap<>();
                for (Map.Entry<Integer, String> e : colMap.entrySet()) {
                    data.put(e.getValue(), cellText(row.getCell(e.getKey())));
                }
                String username = trim(data.get("username"));
                String realName = trim(data.get("realName"));
                String dept = trim(data.get("dept"));
                String roleRaw = trim(data.get("role"));
                String password = trim(data.get("password"));

                if (username.isEmpty() && realName.isEmpty()) {
                    continue;   // 空行跳过
                }
                total++;
                int rowNo = r + 1;   // Excel 行号（1-based，含表头）

                // ---------- 校验
                if (username.isEmpty()) {
                    errors.add(error(rowNo, username, "用户名为空"));
                    continue;
                }
                if (!USERNAME_RE.matcher(username).matches()) {
                    errors.add(error(rowNo, username, "用户名需为 3~32 位字母、数字或下划线"));
                    continue;
                }
                if (realName.isEmpty()) {
                    errors.add(error(rowNo, username, "姓名为空"));
                    continue;
                }
                if (realName.length() > 32) {
                    errors.add(error(rowNo, username, "姓名过长（≤32 字）"));
                    continue;
                }
                if (dept.length() > 60) {
                    errors.add(error(rowNo, username, "院系班级过长（≤60 字）"));
                    continue;
                }
                if (!seen.add(username.toLowerCase())) {
                    errors.add(error(rowNo, username, "文件内用户名重复"));
                    continue;
                }
                Long exists = userMapper.selectCount(new LambdaQueryWrapper<User>()
                        .eq(User::getUsername, username));
                if (exists != null && exists > 0) {
                    errors.add(error(rowNo, username, "用户名已存在（跳过）"));
                    continue;
                }
                String role = resolveRole(roleRaw, defaultRole);
                if (role == null) {
                    errors.add(error(rowNo, username, "角色只能是「学生」或「教师」"));
                    continue;
                }
                if (!password.isEmpty() && password.length() < 6) {
                    errors.add(error(rowNo, username, "密码至少 6 位"));
                    continue;
                }

                User u = new User();
                u.setUsername(username);
                u.setPassword(encoder.encode(password.isEmpty() ? DEFAULT_PASSWORD : password));
                u.setRealName(realName);
                u.setRole(role);
                String finalDept = forceDept != null && !forceDept.isBlank() ? forceDept : dept;
                u.setDept(finalDept.isEmpty() ? null : finalDept);
                u.setCreditScore(100);
                u.setStatus(1);
                u.setDeleted(0);
                u.setCreatedAt(LocalDateTime.now());
                toInsert.add(u);
                success++;
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("导入 Excel 解析失败", e);
            throw new BizException(400, "无法解析文件：" + e.getMessage());
        }

        if (toInsert.isEmpty()) {
            return Map.of("total", total, "success", 0, "failed", errors.size(),
                    "errors", errors, "message", "没有可导入的数据");
        }
        for (User u : toInsert) {
            userMapper.insert(u);
        }
        return Map.of(
                "total", total,
                "success", toInsert.size(),
                "failed", errors.size(),
                "errors", errors,
                "defaultPassword", DEFAULT_PASSWORD,
                "message", "成功导入 " + toInsert.size() + " 条，失败 " + errors.size() + " 条");
    }

    private String resolveRole(String raw, String defaultRole) {
        String d = defaultRole == null || defaultRole.isBlank() ? "STUDENT" : defaultRole.toUpperCase();
        if (raw == null || raw.isBlank()) {
            return "STUDENT".equals(d) || "TEACHER".equals(d) ? d : "STUDENT";
        }
        String s = raw.trim().toLowerCase();
        return switch (s) {
            case "学生", "student", "stu" -> "STUDENT";
            case "教师", "老师", "teacher", "t" -> "TEACHER";
            default -> null;
        };
    }

    private Map<String, Object> error(int row, String username, String reason) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("row", row);
        m.put("username", username);
        m.put("reason", reason);
        return m;
    }

    private String cellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                double d = cell.getNumericCellValue();
                yield d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue();
                } catch (Exception e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> "";
        };
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
