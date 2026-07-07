package com.aethel.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * SPA 璺敱鍥為€€鎺у埗鍣? *
 * <p>Vue 鍓嶇浣跨敤瀹㈡埛绔矾鐢憋紙濡?/chat銆?planning锛夛紝
 * 鐩村埛杩欎簺璺緞鏃跺悗绔繑鍥?index.html锛岃 Vue Router 鎺ョ銆?/p>
 */
@Controller
public class SpaController {

    @GetMapping(value = {
        "/", "/login", "/register", "/chat", "/planning", "/profile",
        "/calendar", "/timer", "/todos", "/agents", "/agent-chat",
        "/reports", "/settings", "/tools"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}