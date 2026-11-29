package com.lab.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.entity.AccessPermit;
import com.lab.security.UserContext;
import com.lab.service.PermitService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/permits")
@RequiredArgsConstructor
public class PermitController {

    private final PermitService permitService;

    @GetMapping
    public Result<List<AccessPermit>> mine() {
        var user = UserContext.require();
        return Result.ok(permitService.listByUser(user.id()));
    }

    /** 生成准入凭证二维码（PNG），门禁扫码核验用 */
    @GetMapping(value = "/{permitNo}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrcode(@PathVariable String permitNo) throws Exception {
        AccessPermit p = permitService.findByNo(permitNo);
        if (p == null) {
            throw new BizException(404, "凭证不存在");
        }
        if (p.getExpireAt() != null && p.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BizException(403, "凭证已过期");
        }
        String content = "LAB-PERMIT:" + permitNo;
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 260, 260);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", out);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(out.toByteArray());
    }
}