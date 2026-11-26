package com.panasiuk.pidkati.config.bookslot;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class TranslationJobExecutorConfig {

    public static final String EXECUTOR_NAME = "translationJobExecutor";

    @Bean(name = EXECUTOR_NAME)
    public TaskExecutor translationJobExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("translate-all-");
        executor.initialize();
        return executor;
    }
}
