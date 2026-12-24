package com.fitnessai.profile;

import com.fitnessai.profile.security.SecurityConfig;
import com.fitnessai.profile.service.ProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:profiles;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "events.redis.enabled=false"
})
@AutoConfigureMockMvc
class ProfileIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ProfileService profileService;

    @Test
    void ownProfileViews() throws Exception {
        // no profile yet -> empty, incomplete
        mvc.perform(get("/api/v1/profile/me").with(user(7, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(7))
                .andExpect(jsonPath("$.data.complete").value(false));

        // partial update, case-insensitive enums, BMI computed
        mvc.perform(put("/api/v1/profile/me").with(user(7, "USER")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"age\":30,\"gender\":\"Female\",\"heightCm\":170,\"weightKg\":65}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gender").value("female"))
                .andExpect(jsonPath("$.data.bmi").value(22.5))
                .andExpect(jsonPath("$.data.complete").value(false));
        mvc.perform(put("/api/v1/profile/me").with(user(7, "USER")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"goal\":\"FAT_LOSS\",\"level\":\"beginner\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.age").value(30))
                .andExpect(jsonPath("$.data.goal").value("fat_loss"))
                .andExpect(jsonPath("$.data.complete").value(true));

        // validation
        mvc.perform(put("/api/v1/profile/me").with(user(7, "USER")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"age\":5,\"goal\":\"get_huge\"}"))
                .andExpect(status().isBadRequest());

        // auth boundaries
        mvc.perform(get("/api/v1/profile/me")).andExpect(status().isUnauthorized());

        // user-deleted event handling path
        profileService.deleteForUser(7);
        mvc.perform(get("/api/v1/profile/me").with(user(7, "USER")))
                .andExpect(jsonPath("$.data.age").doesNotExist());
    }

    private static JwtRequestPostProcessor user(long id, String role) {
        return jwt().jwt(j -> j.subject(String.valueOf(id)).claim("role", role))
                .authorities(SecurityConfig.roleAuthorities());
    }
}
