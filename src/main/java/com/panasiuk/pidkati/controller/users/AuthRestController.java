package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.dto.mfa.MfaRequiredResponseDTO;
import com.panasiuk.pidkati.dto.users.AuthErrorResponseDTO;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.LoginRequestDTO;
import com.panasiuk.pidkati.dto.users.RegisterRequestDTO;
import com.panasiuk.pidkati.dto.users.SessionLimitResponseDTO;
import com.panasiuk.pidkati.security.auth.AuthCookieService;
import com.panasiuk.pidkati.service.users.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class AuthRestController {

    private final AuthService authService;
    private final AuthCookieService authCookieService;

    @GetMapping("/check-availability")
    public Map<String, Boolean> checkAvailability(
            @RequestParam(required = false) String login,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String excludeLogin
    ) {
        return authService.checkAvailability(login, email, phone, excludeLogin);
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponseDTO> register(@RequestBody RegisterRequestDTO req,
                                                    HttpServletRequest request) {
        if (req.getEmail() == null || req.getPassword() == null ||
                req.getFirstName() == null || req.getLastName() == null ||
                req.getLogin() == null) {
            return ResponseEntity.badRequest().build();
        }

        AuthResponseDTO response = authService.register(req, request);
        
        if (response.getError() != null) {
            return ResponseEntity.status(409).body(response);
        }
        
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequestDTO req, HttpServletRequest request) {
        if (req.getPassword() == null
                || (req.getEmail() == null && req.getLogin() == null && req.getPhone() == null)) {
            return ResponseEntity.badRequest().build();
        }

        Object result = authService.login(req, request);
        
        if (result == null) {
            AuthErrorResponseDTO errorResponse = new AuthErrorResponseDTO()
                    .setError("INVALID_CREDENTIALS")
                    .setMessage("Invalid email/username or password");
            return ResponseEntity.status(401).body(errorResponse);
        }
        
        if (result instanceof SessionLimitResponseDTO) {
            return ResponseEntity.status(429).body(result);
        }

        if (result instanceof MfaRequiredResponseDTO) {
            return ResponseEntity.ok(result);
        }
        
        if (result instanceof AuthResponseDTO) {
            return ResponseEntity.ok(result);
        }
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authCookieService.clear(request, response);
        return ResponseEntity.noContent().build();
    }

}