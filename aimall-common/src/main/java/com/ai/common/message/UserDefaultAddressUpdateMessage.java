package com.ai.common.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDefaultAddressUpdateMessage {
    private Long userId;
    private Long oldAddressId;
    private Long newAddressId;
}
