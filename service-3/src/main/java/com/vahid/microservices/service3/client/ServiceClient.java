package com.vahid.microservices.service3.client;

import com.vahid.microservices.service3.model.MessageDto;
import com.vahid.microservices.service3.model.ServiceStats;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

// تماس‌گیرنده با سرویس ۱ و ۲ — آدرس را هاردکد نمی‌کنیم (نه localhost:8081)
// بلکه از Eureka می‌پرسیم: «سرویس ۱ الان کجاست؟»
// این همان Service Discovery است که گیت‌وی هم با lb:// انجام می‌دهد،
// فقط اینجا خودمان با DiscoveryClient انجامش می‌دهیم تا مکانیزم دیده شود
@Component
public class ServiceClient {

    private final DiscoveryClient discoveryClient;
    private final RestTemplate restTemplate;

    public ServiceClient(DiscoveryClient discoveryClient, RestTemplate restTemplate) {
        this.discoveryClient = discoveryClient;
        this.restTemplate = restTemplate;
    }

    // همه پیام‌های سرویس ۱ — GET /messages
    public List<MessageDto> getMessages() {
        String baseUrl = serviceBaseUrl("service-1");
        MessageDto[] messages = restTemplate.getForObject(baseUrl + "/messages", MessageDto[].class);
        return messages == null ? List.of() : Arrays.asList(messages);
    }

    // آمار سرویس ۲ — GET /stats
    public ServiceStats getStats() {
        String baseUrl = serviceBaseUrl("service-2");
        return restTemplate.getForObject(baseUrl + "/stats", ServiceStats.class);
    }

    // آدرس یک سرویس را از Eureka بگیر: اولین نمونه‌ی ثبت‌شده
    // اگر سرویس در Eureka نباشد، با پیام روشن خطا می‌دهیم (نه NullPointerException)
    private String serviceBaseUrl(String serviceId) {
        List<ServiceInstance> instances = discoveryClient.getInstances(serviceId);
        if (instances == null || instances.isEmpty()) {
            throw new IllegalStateException("سرویس " + serviceId + " در Eureka پیدا نشد — اول آن را بالا بیاورید");
        }
        return instances.get(0).getUri().toString();
    }
}
