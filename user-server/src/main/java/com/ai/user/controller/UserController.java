package com.ai.user.controller;

import cn.hutool.core.lang.TypeReference;
import com.ai.api.dto.UserLoginDTO;
import com.ai.common.results.Result;
import com.ai.common.utils.CacheUtils;
import com.ai.common.utils.UserContext;
import com.ai.user.pojo.dto.UserBindEmailDTO;
import com.ai.user.pojo.dto.UserBindPhoneDTO;
import com.ai.user.pojo.dto.UserRegisterDTO;
import com.ai.user.pojo.dto.UserResetPasswordDTO;
import com.ai.user.pojo.entity.User;
import com.ai.user.pojo.vo.UserVO;
import com.ai.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static com.ai.common.enums.StatusCode.*;


@Slf4j
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final CacheUtils cacheUtils;

    @PostMapping("/login/info")
    public Result<UserLoginDTO> getUserLoginInfo(@RequestBody UserLoginDTO userLoginDTO) {
        return Result.success(SUCCESS_GET_USER_LOGIN_INFO, userService.getUserLoginInfo(userLoginDTO));
    }

    @PostMapping("/login/code")
    Result<UserLoginDTO> loginByCode(@RequestBody UserLoginDTO userLoginDTO){
        return Result.success(SUCCESS_USER_LOGIN_BY_CODE, userService.loginByCode(userLoginDTO));
    }

    @PreAuthorize("hasAuthority('USER')")
    @PostMapping("/bind/phone")
    public Result<String> bindPhone(@RequestBody UserBindPhoneDTO userBindPhoneDTO) {
        String maskedPhone = userService.bindPhone(userBindPhoneDTO);
        return Result.success(SUCCESS_BIND_PHONE, maskedPhone);
    }

    @PreAuthorize("hasAuthority('USER')")
    @PostMapping("/bind/email")
    public Result<String> bindEmail(@RequestBody UserBindEmailDTO userBindEmailDTO) {
        String maskedEmail = userService.bindEmail(userBindEmailDTO);
        return Result.success(SUCCESS_BIND_EMAIL, maskedEmail);
    }

    @PreAuthorize("hasAuthority('USER')")
    @PostMapping("/reset/phone")
    public Result<String> resetPhone(@RequestBody UserBindPhoneDTO userBindPhoneDTO) {
        String maskedPhone = userService.resetPhone(userBindPhoneDTO);
        return Result.success(SUCCESS_RESET_PHONE, maskedPhone);
    }

    @PreAuthorize("hasAuthority('USER')")
    @PostMapping("/reset/email")
    public Result<String> resetEmail(@RequestBody UserBindEmailDTO userBindEmailDTO) {
        String maskedEmail = userService.resetEmail(userBindEmailDTO);
        return Result.success(SUCCESS_RESET_EMAIL, maskedEmail);
    }

    @PreAuthorize("hasAuthority('USER')")
    @PostMapping("/reset/password")
    public Result<Void> resetPassword(@RequestBody UserResetPasswordDTO userResetPasswordDTO) {
        userService.resetPassword(userResetPasswordDTO);
        return Result.success(SUCCESS_RESET_PASSWORD);
    }

    @PreAuthorize("hasAuthority('USER')")
    @PutMapping("/reset/nickname")
    public Result<Void> resetNickname(@RequestParam String nickname) {
        userService.resetNickname(nickname);
        return Result.success(SUCCESS_RESET_NICKNAME);
    }

    @PostMapping("/code/phone")
    public Result<Void> sendPhoneCode(@RequestParam String phone) {
        userService.sendPhoneCode(phone);
        return Result.success(SUCCESS_SEND_PHONE_CODE);
    }

    @PostMapping("/code/email")
    public Result<Void> sendEmailCode(@RequestParam String email) {
        userService.sendEmailCode(email);
        return Result.success(SUCCESS_SEND_EMAIL_CODE);
    }
    
    @PostMapping("/register")
    public Result<Void> register(@RequestBody UserRegisterDTO userRegisterDTO) {
        userService.register(userRegisterDTO);
        return Result.success(SUCCESS_REGISTER);
    }

    @GetMapping("/register/username")
    public Result<Void> checkUsername(@RequestParam String username) {
        userService.checkUsernameExist(username);
        return Result.success(USERNAME_NOT_USED);
    }

    @GetMapping("/register/phone")
    public Result<Void> checkPhone(@RequestParam String phone) {
        userService.checkPhoneExist(phone);
        return Result.success(PHONE_NOT_USED);
    }

    @GetMapping("/register/email")
    public Result<Void> checkEmail(@RequestParam String email) {
        userService.checkEmailExist(email);
        return Result.success(EMAIL_NOT_USED);
    }

    @PreAuthorize("hasAuthority('USER')")
    @GetMapping("/info")
    public Result<UserVO> getUserInfo() {
        return Result.success(SUCCESS_WITH_DATA, userService.getUserinfo());
    }

    // Test Implementation TODO delete
    @GetMapping("/hi")
    public Result<String> hi() {
        Long userId = UserContext.getUserId();
        Set<String> roles = UserContext.getRoles();
        log.info("User ID: {}", userId);
        log.info("User Roles: {}", roles);
        return Result.success(SUCCESS_WITH_DATA, userId + " " + roles);
        //return Result.error(50001, "error");
    }

    @GetMapping("/test/{id}")
    public Result<List<User>> test(@PathVariable Long id) throws Exception {
        return Result.success(SUCCESS_WITH_DATA, cacheUtils.getWithLogicalExpire("test", new TypeReference<>() {}, () -> userService.lambdaQuery().list(), Duration.ofSeconds(3)));
    }

    @GetMapping("/auth")
    @PreAuthorize("hasAuthority('ADMIN')")
    public Result<String> testAuth() {
        return Result.success(SUCCESS_WITH_DATA, "auth success");
    }
}
