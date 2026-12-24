package com.neuedu.cloudhospital.modules.base.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.modules.base.dto.LoginRequest;
import com.neuedu.cloudhospital.modules.base.service.AuthService;
import com.neuedu.cloudhospital.modules.base.vo.LoginResult;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 契约：POST /auth/login 公开，GET /auth/me 需令牌。 */
@RestController
@RequestMapping("/api/v1/auth")
@Profile({"mysql", "test"})
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponses.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<CurrentUserDTO> me() {
        return ApiResponses.ok(authService.currentUser());
    }
}
