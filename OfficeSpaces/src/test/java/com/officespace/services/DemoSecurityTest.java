package com.officespace.services;

import com.officespace.configs.SecurityConfig;
import com.officespace.controllers.PropertyController;
import com.officespace.entities.Role;
import com.officespace.entities.User;
import com.officespace.security.JwtAuthenticationFilter;
import com.officespace.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers=PropertyController.class, properties="CORS_ALLOWED_ORIGINS=https://demo.example")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class DemoSecurityTest {
    @Autowired MockMvc mvc;
    @MockBean JwtService jwt;
    @MockBean UserDetailsService users;
    @MockBean PropertyServiceImpl properties;
    @MockBean PropertyImageServiceImpl images;
    @MockBean PropertyAvailabilityService availability;

    @Test void publicAndProtectedRoutes() throws Exception {
        mvc.perform(get("/properties/approved")).andExpect(status().isOk());
        mvc.perform(get("/users")).andExpect(status().isForbidden());
        mvc.perform(get("/requests")).andExpect(status().isForbidden());
        mvc.perform(delete("/properties/7")).andExpect(status().isForbidden());
        mvc.perform(get("/test-email")).andExpect(status().isForbidden());
    }

    @Test void onlyActiveAdminCanApprove() throws Exception {
        User actor = new User();
        actor.setRole(Role.OWNER);
        actor.setIsActive(true);
        when(jwt.extractUsername("mock")).thenReturn("demo");
        when(users.loadUserByUsername("demo")).thenReturn(actor);
        when(jwt.isTokenValid("mock", actor)).thenReturn(true);
        mvc.perform(put("/properties/approve/7").header("Authorization","Bearer mock")).andExpect(status().isForbidden());
        actor.setRole(Role.ADMIN);
        actor.setIsActive(false);
        mvc.perform(put("/properties/approve/7").header("Authorization","Bearer mock")).andExpect(status().isForbidden());
        actor.setIsActive(true);
        mvc.perform(put("/properties/approve/7").header("Authorization","Bearer mock")).andExpect(status().isOk());
        verify(properties).setApproval(7, true);
    }

    @Test void onlyConfiguredOrigin() throws Exception {
        mvc.perform(options("/properties").header("Origin","https://demo.example")
            .header("Access-Control-Request-Method","POST")).andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin","https://demo.example"));
        mvc.perform(options("/properties").header("Origin","https://other.example")
            .header("Access-Control-Request-Method","POST")).andExpect(status().isForbidden());
    }
}
