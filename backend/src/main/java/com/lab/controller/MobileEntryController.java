package com.lab.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 移动端入口跳转：/mobile/ 与 /mobile 统一跳到 /mobile/index.html。
 * 静态资源目录不会被自动当目录索引处理，这里显式重定向一次。
 */
@Controller
public class MobileEntryController {

    @GetMapping({"/mobile", "/mobile/"})
    public String mobileIndex() {
        return "redirect:/mobile/index.html";
    }
}
