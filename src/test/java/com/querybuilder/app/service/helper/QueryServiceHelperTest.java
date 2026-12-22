package com.querybuilder.app.service.helper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.querybuilder.app.service.SchemaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QueryServiceHelperTest {

    private SchemaService schemaService;
    private OfflineSqlFallbackService fallbackService;

    @BeforeEach
    void setUp() throws IOException {
        schemaService = new SchemaService(new ObjectMapper());
        fallbackService = new OfflineSqlFallbackService();
    }

    @Test
    void usesTwoStageOpenAiPipelineWhenConfiguredAndStripsMarkdown() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(chatResponse("users, orders"))
                .thenReturn(chatResponse("```sql\nSELECT u.username FROM users u JOIN orders o ON u.id = o.user_id\n```"));

        @SuppressWarnings("unchecked")
        ObjectProvider<ChatModel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(chatModel);

        QueryServiceHelper helper = new QueryServiceHelper(
                schemaService, fallbackService, provider,
                "sk-real-test-key", "auto", true, "H2 (ANSI SQL)"
        );

        QueryServiceHelper.SqlGenerationOutcome outcome =
                helper.generateWithFallback("Get users with orders");

        assertThat(outcome.generationMode()).isEqualTo("OPENAI");
        assertThat(outcome.identifiedTables()).containsExactly("users", "orders");
        assertThat(outcome.sqlQuery())
                .isEqualTo("SELECT u.username FROM users u JOIN orders o ON u.id = o.user_id");
    }

    @Test
    void fallsBackToOfflineEngineWhenOpenAiCallFails() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("Connection timed out"));

        @SuppressWarnings("unchecked")
        ObjectProvider<ChatModel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(chatModel);

        QueryServiceHelper helper = new QueryServiceHelper(
                schemaService, fallbackService, provider,
                "sk-real-test-key", "auto", true, "H2 (ANSI SQL)"
        );

        QueryServiceHelper.SqlGenerationOutcome outcome =
                helper.generateWithFallback("Show all active users");

        assertThat(outcome.generationMode()).isEqualTo("OFFLINE_FALLBACK");
        assertThat(outcome.identifiedTables()).contains("users");
        assertThat(outcome.sqlQuery()).containsIgnoringCase("SELECT");
    }

    @Test
    void usesOfflineModeWhenApiKeyIsPlaceholder() {
        @SuppressWarnings("unchecked")
        ObjectProvider<ChatModel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        QueryServiceHelper helper = new QueryServiceHelper(
                schemaService, fallbackService, provider,
                "demo-key", "auto", true, "H2 (ANSI SQL)"
        );

        assertThat(helper.isLiveAiConfigured()).isFalse();
        QueryServiceHelper.SqlGenerationOutcome outcome =
                helper.generateWithFallback("List products with low stock");
        assertThat(outcome.generationMode()).isEqualTo("OFFLINE_FALLBACK");
        assertThat(outcome.identifiedTables()).contains("products");
    }

    private ChatResponse chatResponse(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
