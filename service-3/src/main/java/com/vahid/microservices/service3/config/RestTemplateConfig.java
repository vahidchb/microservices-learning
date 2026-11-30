package com.vahid.microservices.service3.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

// RestTemplate یعنی «کلاینت HTTP ساده»: با آن به سرویس‌های دیگر GET می‌زنیم
// (در درس‌های بعد، همین کار را با WebClient و Feign هم می‌شود کرد)
@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
