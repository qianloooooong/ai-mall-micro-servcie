package com.ai.item;

import com.ai.api.config.DefaultFeignConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@Import({com.ai.common.results.ResultHttpStatusAdvice.class,
        com.ai.common.config.MvcConfig.class,
        com.ai.common.config.JacksonConfig.class,
        com.ai.common.config.CacheConfig.class,
        com.ai.common.config.RabbitMQConfig.class,
        com.ai.common.config.MyBatisConfig.class,
        com.ai.common.config.BloomFilterUtilsConfig.class,
        com.ai.common.handler.GlobalExceptionHandler.class})
@EnableFeignClients(basePackages = "com.ai.api.client", defaultConfiguration = DefaultFeignConfig.class)
@SpringBootApplication
public class ItemServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ItemServerApplication.class, args);
    }

}
