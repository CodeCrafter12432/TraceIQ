package com.traceiq.api.user.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.traceiq.api.config.SecurityConfig;
import com.traceiq.api.security.CustomUserDetailsService;
import com.traceiq.api.security.JwtAuthenticationFilter;
import com.traceiq.api.security.JwtService;
import com.traceiq.api.user.service.UserService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import org.springframework.http.MediaType;

@WebMvcTest(UserController.class)
@Import({
    SecurityConfig.class,
    JwtAuthenticationFilter.class
})
class UserControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void userShouldNotBeAbleToDeleteUser() throws Exception {

        mockMvc.perform(
                delete("/api/v1/users/12")
                        .with(user("alice@gmail.com")
                                .roles("USER"))
        )
        .andExpect(status().isForbidden());
    }
    @Test
void adminShouldBeAbleToDeleteUser() throws Exception {

    mockMvc.perform(
            delete("/api/v1/users/12")
                    .with(user("traceiqadmin@gmail.com")
                            .roles("ADMIN"))
    )
    .andExpect(status().isNoContent());
}
@Test
void unauthenticatedUserShouldNotBeAbleToDeleteUser() throws Exception {

    mockMvc.perform(
            delete("/api/v1/users/12")
    )
    .andExpect(status().isUnauthorized());
}
@Test
void userShouldBeAbleToUpdateOwnUser() throws Exception {

    mockMvc.perform(
            put("/api/v1/users/12")
                    .with(user("alice@gmail.com")
                            .roles("USER"))
                    .contentType("application/json")
                    .content("""
                        {
                            "name": "Alice Updated"
                        }
                        """)
    )
    .andExpect(status().isOk());
}
}