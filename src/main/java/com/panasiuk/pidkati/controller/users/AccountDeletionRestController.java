package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.service.users.AccountDeletionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/account-deletion")
public class AccountDeletionRestController {

    private final AccountDeletionService accountDeletionService;

    @PostMapping("/cancel")
    public ResponseEntity<CancelAccountDeletionResponse> cancel(@RequestBody CancelAccountDeletionRequest request) {
        accountDeletionService.cancelByToken(request.getToken());
        return ResponseEntity.ok(new CancelAccountDeletionResponse(true));
    }

    public static class CancelAccountDeletionRequest {
        private String token;

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }
    }

    public record CancelAccountDeletionResponse(boolean cancelled) {}
}
