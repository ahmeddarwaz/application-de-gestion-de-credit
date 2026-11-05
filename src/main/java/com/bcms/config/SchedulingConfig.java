package com.bcms.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring's background task scheduling for overdue detection cron jobs.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
