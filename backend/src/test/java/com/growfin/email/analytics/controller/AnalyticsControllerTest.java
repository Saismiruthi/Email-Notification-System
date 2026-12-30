
package com.growfin.email.analytics.controller;

import com.growfin.email.analytics.dto.AnalyticsSummaryResponse;
import com.growfin.email.analytics.dto.DailyEmailActivityResponse;
import com.growfin.email.analytics.service.AnalyticsService;
import com.growfin.email.config.SecurityConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsController.class)
@Import(SecurityConfig.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void adminShouldAccessSummary() throws Exception {

        when(analyticsService.getSummary(null, null))
                .thenReturn(new AnalyticsSummaryResponse(
                        100, 10, 5, 70, 10, 5, 70.0
                ));

        mockMvc.perform(get("/api/analytics/summary")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        ))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmails").value(100))
                .andExpect(jsonPath("$.successRate").value(70.0));
    }

    @Test
    void adminShouldAccessDailyActivity() throws Exception {

        when(analyticsService.getDailyActivity(null, null))
                .thenReturn(List.of(
                        new DailyEmailActivityResponse(
                                LocalDate.of(2026, 12, 30),
                                5, 2, 10, 1, 0
                        )
                ));

        mockMvc.perform(get("/api/analytics/daily")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        ))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].queued").value(5))
                .andExpect(jsonPath("$[0].sent").value(10));
    }

    @Test
    void userShouldNotAccessAnalytics() throws Exception {

        mockMvc.perform(get("/api/analytics/summary")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportShouldNotAccessAnalytics() throws Exception {

        mockMvc.perform(get("/api/analytics/daily")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_SUPPORT")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserShouldNotAccessAnalytics() throws Exception {

        mockMvc.perform(get("/api/analytics/summary"))
                .andExpect(status().isUnauthorized());
    }
}
