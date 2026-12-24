package com.fitnessai.charts;

import com.fitnessai.charts.client.ServiceClient;
import com.fitnessai.charts.client.ServiceClient.Service;
import com.fitnessai.charts.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ChartsIntegrationTest {

    @Autowired MockMvc mvc;
    @MockitoBean ServiceClient client;
    @MockitoBean StringRedisTemplate redis;

    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);

    @BeforeEach
    void cacheMisses() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @Test
    void ownDashboardAggregatesAndCaches() throws Exception {
        when(client.data(Service.PROFILE, "/api/v1/profile/me", "tok-7"))
                .thenReturn(Map.of("bmi", 27.1, "goal", "fat_loss", "complete", true));
        when(client.data(Service.CHAT, "/api/v1/chat/stats/me", "tok-7"))
                .thenReturn(Map.of("conversations", 3, "messagesSent", 14, "messagesByDay", Map.of("2026-10-11", 4)));
        when(client.data(Service.FILE, "/api/v1/files", "tok-7"))
                .thenReturn(Map.of("files", List.of(Map.of("type", "upload"), Map.of("type", "generated"))));

        mvc.perform(get("/api/v1/charts/me").with(user(7, "USER", "tok-7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bmiCategory").value("overweight"))
                .andExpect(jsonPath("$.data.kpis.messagesSent").value(14))
                .andExpect(jsonPath("$.data.kpis.files").value(2))
                .andExpect(jsonPath("$.data.kpis.generatedDocuments").value(1))
                .andExpect(jsonPath("$.data.series.messagesByDay['2026-10-11']").value(4))
                .andExpect(jsonPath("$.data.unavailable.length()").value(0));
        verify(values).set(eq("charts:me:7"), anyString(), any(java.time.Duration.class));
    }

    @Test
    void aDownServiceBlanksOnlyItsSectionAndIsNotCached() throws Exception {
        when(client.data(Service.PROFILE, "/api/v1/profile/me", "tok-8")).thenReturn(Map.of());
        when(client.data(Service.CHAT, "/api/v1/chat/stats/me", "tok-8")).thenThrow(new RuntimeException("down"));
        when(client.data(Service.FILE, "/api/v1/files", "tok-8")).thenReturn(Map.of("files", List.of()));

        mvc.perform(get("/api/v1/charts/me").with(user(8, "USER", "tok-8")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unavailable[0]").value("chat-service"))
                .andExpect(jsonPath("$.data.kpis.messagesSent").value(0))
                .andExpect(jsonPath("$.data.profile").doesNotExist());
        verify(values, never()).set(anyString(), anyString(), any(java.time.Duration.class));
    }

    private static JwtRequestPostProcessor user(long id, String role, String token) {
        return jwt().jwt(j -> j.tokenValue(token).subject(String.valueOf(id)).claim("role", role))
                .authorities(SecurityConfig.roleAuthorities());
    }
}
