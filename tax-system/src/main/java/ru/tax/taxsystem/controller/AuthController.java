package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.AuthResponse;
import ru.tax.taxsystem.dto.LoginRequest;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.security.JwtService;
import ru.tax.taxsystem.service.UserService;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
            User user = userService.findByEmail(request.getEmail());
            String token = jwtService.generateToken(user);
            return ResponseEntity.ok(new AuthResponse(token, user.getEmail(), user.getRole().name()));
        } catch (Exception e) {
            System.out.println(">>> LOGIN ERROR: " + e.getClass().getSimpleName() + " -> " + e.getMessage());
            return ResponseEntity.status(401).body("Invalid email or password");
        }
    }
}