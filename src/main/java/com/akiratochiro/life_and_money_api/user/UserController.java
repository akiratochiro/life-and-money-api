package com.akiratochiro.life_and_money_api.user;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.akiratochiro.life_and_money_api.shared.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        Long userId = CurrentUser.id(jwt);
        User user = userService.findById(userId);
        return UserResponse.from(user);
    }

    @PutMapping("/me/finances")
    @Operation(operationId = "updateMyFinances", summary = "Define o dia do salário e o saldo inicial das finanças pessoais")
    public UserResponse updateFinances(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FinancesRequest request) {
        return UserResponse.from(userService.changeFinances(CurrentUser.id(jwt), request.salaryDay(), request.openingBalance(),
                request.openingBalanceDate()));
    }
}