package com.pranit.praya.ai.config;

import com.pranit.praya.ai.model.AiConstants;
import com.pranit.praya.ai.model.AiProperties;
import com.pranit.praya.ai.model.RateLimitProperties;
import com.pranit.praya.ai.tool.ToolRegistry;
import com.pranit.praya.guardrail.advisor.StrictGuardrailAdvisor;
import com.pranit.praya.shared.security.PublicEndpointProvider;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.execution.ToolExecutionExceptionProcessor;
import org.springframework.ai.tool.resolution.DelegatingToolCallbackResolver;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.beans.factory.ObjectProvider;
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

    /**
     * Builds {@link ToolCallback} instances once from {@link ToolRegistry} so both
     * {@link #toolCallingManager} and {@link #chatClient} share the same callbacks with zero duplication.
     */
    @Bean
    public List<ToolCallback> registeredToolCallbacks(ToolRegistry toolRegistry) {
        final Object[] tools = toolRegistry.tools();
        return tools.length == 0 ? List.of() : List.of(ToolCallbacks.from(tools));
    }

    /**
     * Enables resolution fallback against registered {@link ToolCallback}s so that when
     * {@code tool-search-advisor} (Lucene) discovers tools on an earlier turn in a session and
     * the LLM invokes one directly on a later turn, {@link DefaultToolCallingManager} resolves
     * and executes it immediately instead of throwing {@code No ToolCallback found}.
     */
    @Bean
    public ToolCallingManager toolCallingManager(
            List<ToolCallback> registeredToolCallbacks,
            ObjectProvider<ToolCallbackResolver> existingResolverProvider,
            ObjectProvider<ObservationRegistry> observationRegistryProvider,
            ObjectProvider<ToolExecutionExceptionProcessor> exceptionProcessorProvider
    ) {
        final List<ToolCallbackResolver> resolvers = new ArrayList<>();
        if (!registeredToolCallbacks.isEmpty()) {
            resolvers.add(new StaticToolCallbackResolver(registeredToolCallbacks));
        }
        final ToolCallbackResolver existingResolver = existingResolverProvider.getIfAvailable();
        if (existingResolver != null) {
            resolvers.add(existingResolver);
        }
        final DefaultToolCallingManager.Builder builder = DefaultToolCallingManager.builder()
                .toolCallbackResolver(new DelegatingToolCallbackResolver(resolvers))
                .resolutionFallbackEnabled(true);
        final ObservationRegistry observationRegistry = observationRegistryProvider.getIfAvailable();
        if (observationRegistry != null) {
            builder.observationRegistry(observationRegistry);
        }
        final ToolExecutionExceptionProcessor exceptionProcessor = exceptionProcessorProvider.getIfAvailable();
        if (exceptionProcessor != null) {
            builder.toolExecutionExceptionProcessor(exceptionProcessor);
        }
        return builder.build();
    }

    @Bean("chatClient")
    public ChatClient chatClient(
            ChatClient.Builder builder,
            StrictGuardrailAdvisor strictGuardrailAdvisor,
            List<Advisor> sessionAdvisors,
            ToolCallingAdvisor.Builder<?> toolSearchAdvisorBuilder,
            ToolRegistry toolRegistry,
            List<ToolCallback> registeredToolCallbacks
    ) {
        final List<Advisor> advisors = new ArrayList<>();
        advisors.add(strictGuardrailAdvisor);
        advisors.addAll(sessionAdvisors);
        advisors.add(toolSearchAdvisorBuilder.build());
        final ChatClient.Builder configured = builder
                .defaultSystem(AiConstants.buildSystemPrompt(toolRegistry.buildCapabilityList()))
                .defaultAdvisors(advisors);
        if (!registeredToolCallbacks.isEmpty()) configured.defaultTools(registeredToolCallbacks);
        return configured.build();
    }
}
