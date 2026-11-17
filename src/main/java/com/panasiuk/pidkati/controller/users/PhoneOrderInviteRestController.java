package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.PhoneOrderInviteCompleteRequestDTO;
import com.panasiuk.pidkati.dto.users.PhoneOrderInviteValidateResponseDTO;
import com.panasiuk.pidkati.service.shop.PhoneOrderInviteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints for the phone-order account-completion flow.
 *
 * <p>{@code GET  /api/auth/phone-order-invite/validate?token=...} — pre-fills the
 * complete-account page (name, masked phone, order id, account status).
 *
 * <p>{@code POST /api/auth/phone-order-invite/complete} — sets email + password on
 * the phone-only account, consumes the invite + email-verification tokens and
 * signs the customer in (returns a JWT).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/phone-order-invite")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class PhoneOrderInviteRestController {

    private final PhoneOrderInviteService phoneOrderInviteService;

    @GetMapping("/validate")
    public ResponseEntity<PhoneOrderInviteValidateResponseDTO> validate(@RequestParam("token") String token) {
        return ResponseEntity.ok(phoneOrderInviteService.validateInvite(token));
    }

    @PostMapping("/complete")
    public ResponseEntity<AuthResponseDTO> complete(
            @Valid @RequestBody PhoneOrderInviteCompleteRequestDTO body,
            HttpServletRequest request) {
        return ResponseEntity.ok(phoneOrderInviteService.completeAccount(body, request));
    }
}
