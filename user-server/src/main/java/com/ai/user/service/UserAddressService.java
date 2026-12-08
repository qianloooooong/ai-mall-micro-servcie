package com.ai.user.service;

import com.ai.common.message.UserDefaultAddressUpdateMessage;
import com.ai.user.pojo.dto.UserAddressDTO;
import com.ai.user.pojo.entity.UserAddress;
import com.ai.user.pojo.vo.UserAddressVO;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface UserAddressService extends IService<UserAddress> {

    List<UserAddressVO> getlist();

    UserAddressVO getOne(Long id);

    void add(UserAddressDTO userAddressDTO);

    void updateAddress(UserAddressDTO userAddressDTO);

    void setDefaultAddress(Long id);

    void updateUserDefaultAddress(UserDefaultAddressUpdateMessage message);
}
