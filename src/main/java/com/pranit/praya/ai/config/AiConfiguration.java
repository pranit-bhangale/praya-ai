package com.pranit.praya.ai.config;

import com.pranit.praya.ai.model.AiConstants;
import com.pranit.praya.ai.model.AiProperties;
import com.pranit.praya.ai.model.RateLimitProperties;
import com.pranit.praya.ai.tool.ToolRegistry;
import com.pranit.praya.guardrail.advisor.StrictGuardrailAdvisor;
import com.pranit.praya.shared.security.PublicEndpointProvider;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.ArrayList;
import java.util.List;

/**
 * Spring AI configuration registering in-memory session storage with sliding-window compaction
 * and the pre-configured {@link ChatClient} bean backed by {@link StrictGuardrailAdvisor}.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties({AiProperties.class, RateLimitProperties.class})
public class AiConfiguration {

    @Bean
    public PublicEndpointProvider aiPublicEndpoints() {
        return () -> new String[]{"/", "/index.html", "/api/chat/**"};
    }

    @Bean
    @ConditionalOnMissingBean
    public SessionRepository sessionRepository() {
        return InMemorySessionRepository.builder().build();
    }

    @Bean
    @ConditionalOnMissingBean
    public SessionService sessionService(SessionRepository sessionRepository, AiProperties properties) {
        return DefaultSessionService.builder()
                .sessionRepository(sessionRepository)
                .defaultTimeToLive(properties.sessionTtl())
                .build();
    }

    @Bean
    public List<Advisor> sessionAdvisors(SessionService sessionService, AiProperties properties) {
        return SessionAdvisors.builder(sessionService)
                .compaction(new TurnCountTrigger(properties.compactionTriggerTurns()),
                        WindowCompactionStrategy.builder()
                                .lastTurns(properties.compactionLastTurns())
                                .build())
                .build();
    }

    @Bean("chatClient")
    public ChatClient chatClient(
            ChatClient.Builder builder,
            StrictGuardrailAdvisor strictGuardrailAdvisor,
            List<Advisor> sessionAdvisors,
            ToolCallingAdvisor.Builder<?> toolSearchAdvisorBuilder,
            ToolRegistry toolRegistry
    ) {
        final List<Advisor> advisors = new ArrayList<>();
        advisors.add(strictGuardrailAdvisor);
        advisors.addAll(sessionAdvisors);
        advisors.add(toolSearchAdvisorBuilder.build());
        final ChatClient.Builder configured = builder
                .defaultSystem(AiConstants.buildSystemPrompt(toolRegistry.buildCapabilityList()))
                .defaultAdvisors(advisors);
        final Object[] tools = toolRegistry.tools();
        if (tools.length > 0) configured.defaultTools(tools);
        return configured.build();
    }
}
