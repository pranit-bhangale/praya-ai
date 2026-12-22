package com.pranit.praya.guardrail.config;

import com.pranit.praya.guardrail.advisor.StrictGuardrailAdvisor;
import com.pranit.praya.guardrail.properties.GuardrailProperties;
import com.pranit.praya.guardrail.service.GuardrailService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Internal Spring configuration for the guardrail module.
 * Registers {@link GuardrailProperties} and exposes {@link StrictGuardrailAdvisor} as a bean
 * so consuming modules never access internal guardrail packages.
 */
@Configuration
@EnableConfigurationProperties(GuardrailProperties.class)
public class GuardrailConfiguration {

    @Bean
    public StrictGuardrailAdvisor strictGuardrailAdvisor(GuardrailService service, GuardrailProperties properties) {
        return new StrictGuardrailAdvisor(service, properties);
    }
}
