package com.example.fitnestracker.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DebugController {

    @GetMapping("/debug/auth")
    public String debugAuth(Authentication authentication) {
        if (authentication == null) {
            return "KEIN Authentication-Objekt vorhanden";
        }
        return "LOGIN OK | user=" + authentication.getName() + " | authenticated=" + authentication.isAuthenticated();
    }
}
