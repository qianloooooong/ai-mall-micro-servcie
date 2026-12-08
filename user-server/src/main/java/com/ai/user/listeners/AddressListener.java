package com.ai.user.listeners;

import com.ai.common.exception.AddressException;
import com.ai.common.message.UserDefaultAddressUpdateMessage;
import com.ai.user.service.UserAddressService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import static com.ai.common.constants.RabbitMQConstants.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class AddressListener {
    private final UserAddressService userAddressService;

    @RabbitListener(
        bindings = @QueueBinding(
            exchange = @Exchange(value = EXCHANGE_USER_ADDRESS_DIRECT, durable = "true", type = "direct"),
            value = @Queue(value = QUEUE_USER_ADDRESS_UPDATE_DEFAULT, durable = "true"),
            key = ROUTING_KEY_USER_ADDRESS_UPDATE_DEFAULT
        )
    )
    public void updateUserDefaultAddress(UserDefaultAddressUpdateMessage message) {
        try {
            userAddressService.updateUserDefaultAddress(message);
        } catch (AddressException e) {
            log.error(e.getMessage());
        }
    }
}
