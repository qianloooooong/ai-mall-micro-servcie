package com.ai.common.config;

import com.ai.common.jackson.StrictLongDeserializer;
import com.ai.common.utils.RedisIdWorker;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class WebConfig {

    @Bean
    @ConditionalOnClass(StringRedisTemplate.class)
    public RedisIdWorker redisIdWorker(StringRedisTemplate template) {
        return new RedisIdWorker(template);
    }

    @Bean
    @ConditionalOnClass(com.fasterxml.jackson.databind.ObjectMapper.class)
    public Jackson2ObjectMapperBuilderCustomizer idJacksonCustomizer() {
        return builder -> builder
                .serializerByType(Long.class, ToStringSerializer.instance)
                .serializerByType(Long.TYPE, ToStringSerializer.instance)
                .deserializerByType(Long.class, new StrictLongDeserializer());
    }
}
