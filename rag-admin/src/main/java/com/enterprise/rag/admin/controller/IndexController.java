package com.enterprise.rag.admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 首页 Controller
 */
@Controller
public class IndexController {

    @GetMapping("/")
    public String index() {
        return "forward:/static/index.html";
    }
}
