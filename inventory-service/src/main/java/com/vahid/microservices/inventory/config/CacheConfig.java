package com.vahid.microservices.inventory.config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Configuration;
// اگر Redis خوابیده باشد، کش نباید کل سرویس را بخواباند: خطای کش فقط لاگ می‌شود
// و خواندن از دیتابیس ادامه پیدا می‌کند.
@Configuration
public class CacheConfig implements CachingConfigurer {
    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);
    @Override public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            public void handleCacheGetError(RuntimeException e, Cache c, Object k) { log.warn("Redis cache get failed: {}", e.getMessage()); }
            public void handleCachePutError(RuntimeException e, Cache c, Object k, Object v) { log.warn("Redis cache put failed: {}", e.getMessage()); }
            public void handleCacheEvictError(RuntimeException e, Cache c, Object k) { log.warn("Redis cache evict failed: {}", e.getMessage()); }
            public void handleCacheClearError(RuntimeException e, Cache c) { log.warn("Redis cache clear failed: {}", e.getMessage()); }
        };
    }
}
