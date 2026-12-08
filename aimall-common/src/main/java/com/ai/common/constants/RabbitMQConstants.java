package com.ai.common.constants;

public interface RabbitMQConstants {
    /* 用户地址交换机 */
    String EXCHANGE_USER_ADDRESS_DIRECT = "user.address.direct";

    String QUEUE_USER_ADDRESS_UPDATE_DEFAULT = "user.address.update.default.queue";
    String ROUTING_KEY_USER_ADDRESS_UPDATE_DEFAULT = "update_default";

    /* */
}
