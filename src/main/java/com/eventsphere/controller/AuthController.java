package com.eventsphere.controller;

import com.eventsphere.dto.AuthDtos.LoginRequest;
import com.eventsphere.dto.AuthDtos.SignupRequest;
import com.eventsphere.dto.AuthDtos.UserResponse;
import com.eventsphere.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    public UserResponse signup(@Valid @RequestBody SignupRequest req,
                               HttpServletRequest request,
                               HttpServletResponse response) {
        return authService.signup(req, request, response);
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest req,
                              HttpServletRequest request,
                              HttpServletResponse response) {
        return authService.login(req, request, response);
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpServletRequest request) {
        authService.logout(request);
        return Map.of("status", "logged_out");
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me() {
        UserResponse user = authService.getCurrentUserOrNull();
        if (user == null) {
            return ResponseEntity.ok().build();
        }
        return ResponseEntity.ok(user);
    }
}
