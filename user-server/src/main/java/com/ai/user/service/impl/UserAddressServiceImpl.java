package com.ai.user.service.impl;

import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.ai.common.exception.AddressException;
import com.ai.common.exception.RedisException;
import com.ai.common.message.UserDefaultAddressUpdateMessage;
import com.ai.common.utils.CacheUtils;
import com.ai.common.utils.RabbitMQUtils;
import com.ai.common.utils.UserContext;
import com.ai.common.utils.Validators;
import com.ai.user.crypto.AesGcmCrypto;
import com.ai.user.keyprovider.KeyProvider;
import com.ai.user.mapper.RegionCodeMapper;
import com.ai.user.mapper.UserAddressMapper;
import com.ai.user.mapper.UserDefaultAddressMapper;
import com.ai.user.pojo.dto.UserAddressDTO;
import com.ai.user.pojo.entity.UserAddress;
import com.ai.user.pojo.entity.UserDefaultAddress;
import com.ai.user.pojo.vo.UserAddressVO;
import com.ai.user.service.RegionCodeService;
import com.ai.user.service.UserAddressService;
import com.ai.user.service.UserDefaultAddressService;
import com.ai.user.utils.MaskedUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import static com.ai.common.constants.RabbitMQConstants.EXCHANGE_USER_ADDRESS_DIRECT;
import static com.ai.common.constants.RabbitMQConstants.ROUTING_KEY_USER_ADDRESS_UPDATE_DEFAULT;
import static com.ai.common.constants.RedisConstants.USER_ADDRESS;
import static com.ai.common.constants.RedisConstants.USER_ADDR_TTL;
import static com.ai.common.enums.StatusCode.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAddressServiceImpl extends ServiceImpl<UserAddressMapper, UserAddress>
    implements UserAddressService {

    private final UserAddressMapper userAddressMapper;

    private final RegionCodeService regionCodeService;

    private final RegionCodeMapper regionCodeMapper;

    private final UserDefaultAddressService userDefaultAddressService;

    private final UserDefaultAddressMapper userDefaultAddressMapper;

    private final AesGcmCrypto aesGcmCrypto;

    private final KeyProvider keyProvider;

    private final RabbitMQUtils rabbitMQUtils;

    private final CacheUtils cacheUtils;

    private static final int IS_DEFAULT = 1;
    private static final int NOT_DEFAULT = 0;

    @Override
    public List<UserAddressVO> getlist() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new AddressException(NULL_USER_ID);
        }

        List<UserAddress> userAddressList = null;
        try {
            userAddressList = cacheUtils.get(
                    "am:user:addr:list:uid:" + userId,
                    new TypeReference<List<UserAddress>>() {},
                    () -> this.lambdaQuery()
                            .eq(UserAddress::getUserId, userId)
                            .list(),
                    Duration.ofMinutes(30)
            );
        } catch (RedisException e) {
            log.error("Redis出现异常: {}", e.getMessage(), e);
            userAddressList = this.lambdaQuery()
                    .eq(UserAddress::getUserId, userId)
                    .list();
        } catch (Exception e) {
            throw new AddressException(QUERY_ADDRESS_FAILURE, e.getMessage());
        }

        if (userAddressList == null || userAddressList.isEmpty()) {
            return List.of();
        }

        return userAddressList.stream().map(userAddress -> UserAddressVO.builder()
                .id(userAddress.getId())
                .address(aesGcmCrypto.decrypt(userAddress.getAddressCipher(), keyProvider.getAesKey(userAddress.getAddressKeyVersion())))
                .phone(aesGcmCrypto.decrypt(userAddress.getPhoneCipher(), keyProvider.getAesKey(userAddress.getPhoneKeyVersion())))
                .regionName(userAddress.getRegionName())
                .name(userAddress.getName())
                .isDefault(userAddress.getIsDefault())
                .build())
                .sorted(Comparator.comparingInt(UserAddressVO::getIsDefault).reversed())
                .toList();
    }

    @Override
    public UserAddressVO getOne(Long id) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new AddressException(NULL_USER_ID);
        }

        UserAddress userAddress = null;
        try {
            userAddress = cacheUtils.get(
                    USER_ADDRESS + id,
                    new TypeReference<UserAddress>() {},
                    () -> this.getById(id),
                    USER_ADDR_TTL
            );
        } catch (RedisException e) {
            log.error("Redis出现异常: {}", e.getMessage(), e);
            userAddress = this.getById(id);
        } catch (Exception e) {
            throw new AddressException(QUERY_ADDRESS_FAILURE, e.getMessage());
        }
        if (userAddress == null || !userAddress.getUserId().equals(userId)) {
            throw new AddressException(INVALID_ADDRESS_ID);
        }

        return UserAddressVO.builder()
                .id(userAddress.getId())
                .address(aesGcmCrypto.decrypt(userAddress.getAddressCipher(), keyProvider.getAesKey(userAddress.getAddressKeyVersion())))
                .phone(aesGcmCrypto.decrypt(userAddress.getPhoneCipher(), keyProvider.getAesKey(userAddress.getPhoneKeyVersion())))
                .regionName(userAddress.getRegionName())
                .name(userAddress.getName())
                .isDefault(userAddress.getIsDefault())
                .build();
    }

    @Override
    public void add(UserAddressDTO userAddressDTO) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new AddressException(NULL_USER_ID);
        }

        String provinceCode = userAddressDTO.getProvinceCode();
        String cityCode = userAddressDTO.getCityCode();
        String countyCode = userAddressDTO.getCountyCode();
        String address = userAddressDTO.getAddress();
        String phone = userAddressDTO.getPhone();
        String name = userAddressDTO.getName();

        if (StrUtil.isBlank(phone)) {
            throw new AddressException(NULL_PHONE);
        }

        if (StrUtil.isBlank(provinceCode) || StrUtil.isBlank(cityCode) || StrUtil.isBlank(countyCode) || StrUtil.isBlank(address)) {
            throw new AddressException(NULL_ADDRESS);
        }

        if (StrUtil.isBlank(name)) {
            throw new AddressException(NULL_CONNECT_NAME);
        }

        if (!Validators.isCnMobile(phone)) {
            throw new AddressException(INVALID_PHONE);
        }

        if ((provinceCode.length() < cityCode.length() && cityCode.length() < countyCode.length()) && !(countyCode.startsWith(cityCode) && cityCode.startsWith(provinceCode))) {
            throw new AddressException(INVALID_ADDRESS);
        }

        String regionName = getRegionName(provinceCode, cityCode, countyCode);
        if (StrUtil.isBlank(regionName)) {
            throw new AddressException(INVALID_ADDRESS);
        }

        String aesCurrentVersion = keyProvider.aesCurrentVersion();
        byte[] addressCipher = aesGcmCrypto.encrypt(address, keyProvider.getAesKey(aesCurrentVersion));
        byte[] phoneCipher = aesGcmCrypto.encrypt(phone, keyProvider.getAesKey(aesCurrentVersion));

        LocalDateTime now = LocalDateTime.now();
        UserAddress userAddress = UserAddress.builder()
                .userId(userId)
                .name(name)
                .provinceCode(provinceCode)
                .cityCode(cityCode)
                .countyCode(countyCode)
                .regionName(regionName)
                .addressKeyVersion(aesCurrentVersion)
                .phoneKeyVersion(aesCurrentVersion)
                .phoneMasked(MaskedUtil.maskedPhone(phone))
                .createTime(now)
                .updateTime(now)
                .addressCipher(addressCipher)
                .phoneCipher(phoneCipher)
                .build();
        boolean saved;
        try {
            saved = save(userAddress);
        } catch (Exception e) {
            throw new AddressException(INSERT_ADDRESS_FAILURE, e.getMessage());
        }
        if (!saved) {
            throw new AddressException(INSERT_ADDRESS_FAILURE);
        }
    }

    private String getRegionName(String provinceCode, String cityCode, String countyCode) {
        return regionCodeMapper.getRegionName(provinceCode, cityCode, countyCode);
    }

    @Override
    public void updateAddress(UserAddressDTO userAddressDTO) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new AddressException(NULL_USER_ID);
        }

        Long id = userAddressDTO.getId();
        String provinceCode = userAddressDTO.getProvinceCode();
        String cityCode = userAddressDTO.getCityCode();
        String countyCode = userAddressDTO.getCountyCode();
        String address = userAddressDTO.getAddress();
        String phone = userAddressDTO.getPhone();
        String name = userAddressDTO.getName();

        if (id == null) {
            throw new AddressException(NULL_ADDRESS_ID);
        }

        String maskedPhone = null;
        if (StrUtil.isNotBlank(phone)) {
            if (!Validators.isCnMobile(phone)) {
                throw new AddressException(INVALID_PHONE);
            } else {
                maskedPhone = MaskedUtil.maskedPhone(phone);
            }
        }

        String regionName = null;
        if (StrUtil.isNotBlank(address)) {
            if (StrUtil.isBlank(provinceCode) || StrUtil.isBlank(cityCode) || StrUtil.isBlank(countyCode)) {
                throw new AddressException(NULL_ADDRESS);
            } else {
                if ((provinceCode.length() < cityCode.length() && cityCode.length() < countyCode.length()) && !(countyCode.startsWith(cityCode) && cityCode.startsWith(provinceCode))) {
                    throw new AddressException(INVALID_ADDRESS);
                }
                regionName = getRegionName(provinceCode, cityCode, countyCode);
                if (StrUtil.isBlank(regionName)) {
                    throw new AddressException(INVALID_ADDRESS);
                }
            }
        }

        String aesCurrentVersion = keyProvider.aesCurrentVersion();
        byte[] addressCipher = null;
        byte[] phoneCipher = null;
        if (StrUtil.isNotBlank(phone)) {
            phoneCipher = aesGcmCrypto.encrypt(phone, keyProvider.getAesKey(aesCurrentVersion));
        }
        if (StrUtil.isNotBlank(address)) {
            addressCipher = aesGcmCrypto.encrypt(address, keyProvider.getAesKey(aesCurrentVersion));
        }

        try {
            boolean updated = lambdaUpdate()
                    .set(StrUtil.isNotBlank(name), UserAddress::getName, name)
                    .set(StrUtil.isNotBlank(maskedPhone), UserAddress::getPhoneMasked, maskedPhone)
                    .set(StrUtil.isNotBlank(regionName), UserAddress::getRegionName, regionName)
                    .set(addressCipher != null, UserAddress::getAddressCipher, addressCipher)
                    .set(phoneCipher != null, UserAddress::getPhoneCipher, phoneCipher)
                    .set(StrUtil.isNotBlank(address), UserAddress::getAddressKeyVersion, aesCurrentVersion)
                    .set(StrUtil.isNotBlank(phone), UserAddress::getPhoneKeyVersion, aesCurrentVersion)
                    .set(StrUtil.isNotBlank(provinceCode), UserAddress::getProvinceCode, provinceCode)
                    .set(StrUtil.isNotBlank(cityCode), UserAddress::getCityCode, cityCode)
                    .set(StrUtil.isNotBlank(countyCode), UserAddress::getCountyCode, countyCode)
                    .set(true, UserAddress::getUpdateTime, LocalDateTime.now())
                    .eq(UserAddress::getId, id)
                    .eq(UserAddress::getUserId, userId)
                    .update();
            if (!updated) {
                throw new AddressException(UPDATE_ADDRESS_FAILURE);
            }
        } catch (Exception e) {
            throw new AddressException(UPDATE_ADDRESS_FAILURE, e.getMessage());
        }

        cacheUtils.delete(USER_ADDRESS + id);
        cacheUtils.delete("am:user:addr:list:uid:" + userId);
    }

    @Override
    @Transactional
    public void setDefaultAddress(Long id) {
        if (id == null) {
            throw new AddressException(NULL_ADDRESS_ID);
        }
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new AddressException(NULL_USER_ID);
        }

        UserDefaultAddress userDefaultAddress = userDefaultAddressService.lambdaQuery()
                .eq(UserDefaultAddress::getUserId, userId)
                .one();

        if (userDefaultAddress == null) {
            userDefaultAddress = UserDefaultAddress.builder()
                    .userId(userId)
                    .addressId(id)
                    .build();
            try {
                userDefaultAddressService.save(userDefaultAddress);
            } catch (Exception e) {
                throw new AddressException(INSERT_DEFAULT_ADDRESS_FAILURE, e.getMessage());
            }

            UserDefaultAddressUpdateMessage addressUpdateMessage = UserDefaultAddressUpdateMessage.builder()
                    .userId(userId)
                    .oldAddressId(null)
                    .newAddressId(id).build();
            sendUpdateDefaultMessageAddressAfterCommit(addressUpdateMessage);
        } else {
            if (id.equals(userDefaultAddress.getAddressId())) {
                return;
            }

            try {
                userDefaultAddressService.lambdaUpdate()
                        .set(true, UserDefaultAddress::getAddressId, id)
                        .eq(UserDefaultAddress::getUserId, userId)
                        .update();
            } catch (Exception e) {
                throw new AddressException(UPDATE_DEFAULT_ADDRESS_FAILURE, e.getMessage());
            }

            cacheUtils.delete(USER_ADDRESS + userDefaultAddress.getAddressId());
            cacheUtils.delete(USER_ADDRESS + id);
            cacheUtils.delete("am:user:addr:list:uid:" + userId);

            UserDefaultAddressUpdateMessage addressUpdateMessage = UserDefaultAddressUpdateMessage.builder()
                    .userId(userId)
                    .oldAddressId(userDefaultAddress.getAddressId())
                    .newAddressId(id).build();

            sendUpdateDefaultMessageAddressAfterCommit(addressUpdateMessage);
        }
    }

    private void sendUpdateDefaultMessageAddressAfterCommit(UserDefaultAddressUpdateMessage message) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitMQUtils.sendMessageWithConfirm(EXCHANGE_USER_ADDRESS_DIRECT, ROUTING_KEY_USER_ADDRESS_UPDATE_DEFAULT, message);
            }
        });
    }

    @Override
    @Transactional
    public void updateUserDefaultAddress(UserDefaultAddressUpdateMessage message) {
        Long userId = message.getUserId();
        Long newAddressId = message.getNewAddressId();
        Long oldAddressId = message.getOldAddressId();

        UserDefaultAddress current = userDefaultAddressService.lambdaQuery()
                .eq(UserDefaultAddress::getUserId, userId)
                .one();

        if (current != null && !newAddressId.equals(current.getAddressId())) {
            return;
        }

        try {
            if (oldAddressId != null) {
                lambdaUpdate()
                        .set(true, UserAddress::getIsDefault, NOT_DEFAULT)
                        .eq(UserAddress::getUserId, userId)
                        .eq(UserAddress::getId, oldAddressId)
                        .update();
            }
            lambdaUpdate()
                    .set(true, UserAddress::getIsDefault, IS_DEFAULT)
                    .eq(UserAddress::getUserId, userId)
                    .eq(UserAddress::getId, newAddressId)
                    .update();
        } catch (Exception e) {
            String detail = JSONUtil.toJsonStr(message);
            throw new AddressException(UPDATE_DEFAULT_ADDRESS_FAILURE, detail);
        }

        if (oldAddressId != null) {
            cacheUtils.delete(USER_ADDRESS + oldAddressId);
        }
        cacheUtils.delete(USER_ADDRESS + newAddressId);
    }
}




