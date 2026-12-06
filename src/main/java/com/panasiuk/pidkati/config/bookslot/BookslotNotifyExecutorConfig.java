package com.panasiuk.pidkati.config.bookslot;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class BookslotNotifyExecutorConfig {

    public static final String EXECUTOR_NAME = "bookingNotifyExecutor";

    @Bean(name = EXECUTOR_NAME)
    public TaskExecutor bookingNotifyExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("booking-notify-");
        executor.initialize();
        return executor;
    }
}
