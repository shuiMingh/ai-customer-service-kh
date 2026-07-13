package com.example.aicustomerservice.document.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Method;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@EnableAsync
@EnableConfigurationProperties(DocumentProperties.class)
public class DocumentTaskExecutorConfig implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(DocumentTaskExecutorConfig.class);

    private final DocumentProperties properties;

    public DocumentTaskExecutorConfig(DocumentProperties properties) {
        this.properties = properties;
    }

    @Bean("documentTaskExecutor")
    public Executor documentTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.async().corePoolSize());
        executor.setMaxPoolSize(properties.async().maxPoolSize());
        executor.setQueueCapacity(properties.async().queueCapacity());
        executor.setThreadNamePrefix(properties.async().threadNamePrefix());
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (Throwable exception, Method method, Object... params) ->
                log.error("Document async task failed in method {}", method.getName(), exception);
    }
}
