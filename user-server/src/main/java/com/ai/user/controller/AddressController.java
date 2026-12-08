package com.ai.user.controller;

import com.ai.common.results.Result;
import com.ai.user.pojo.dto.UserAddressDTO;
import com.ai.user.pojo.vo.UserAddressVO;
import com.ai.user.service.UserAddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.ai.common.enums.StatusCode.*;

@RestController
@RequestMapping("/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final UserAddressService userAddressService;

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('USER')")
    public Result<List<UserAddressVO>> list() {
        List<UserAddressVO> userAddressVOList = userAddressService.getlist();
        return Result.success(SUCCESS_WITH_DATA, userAddressVOList);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER')")
    public Result<Void> add(@RequestBody UserAddressDTO userAddressDTO) {
        userAddressService.add(userAddressDTO);
        return Result.success(SUCCESS_WITHOUT_DATA);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER')")
    public Result<UserAddressVO> getOne(@PathVariable Long id) {
        UserAddressVO userAddressVO = userAddressService.getOne(id);
        return Result.success(SUCCESS_WITH_DATA, userAddressVO);
    }

    @PutMapping
    @PreAuthorize("hasAuthority('USER')")
    public Result<Void> update(@RequestBody UserAddressDTO userAddressDTO) {
        userAddressService.updateAddress(userAddressDTO);
        return Result.success(SUCCESS_WITHOUT_DATA);
    }

    @PutMapping("/default/{id}")
    @PreAuthorize("hasAuthority('USER')")
    public Result<Void> setDefault(@PathVariable Long id) {
        userAddressService.setDefaultAddress(id);
        return Result.success(SUCCESS_WITHOUT_DATA);
    }
}
