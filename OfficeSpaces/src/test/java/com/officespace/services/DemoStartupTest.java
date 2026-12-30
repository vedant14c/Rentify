package com.officespace.services;

import com.officespace.daos.PropertyDao;
import com.officespace.daos.UserDao;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DemoStartupTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry props) {
        String jwt = Base64.getEncoder().encodeToString(UUID.randomUUID().toString().getBytes());
        props.add("security.jwt.secret-key", () -> jwt);
        props.add("spring.datasource.url", () -> "jdbc:h2:mem:spacehub_demo;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        props.add("spring.datasource.username", () -> "sa");
        props.add("spring.datasource.password", () -> "");
        props.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        props.add("DEMO_SEED", () -> "true");
        props.add("DEMO_OWNER_PASSWORD", () -> "");
        props.add("DEMO_ADMIN_PASSWORD", () -> "");
    }

    @Autowired DemoSeed seed;
    @Autowired PropertyDao properties;
    @Autowired UserDao users;
    @Autowired MockMvc mvc;

    @Autowired com.officespace.security.JwtService tokens;

    @Test void actualOwnerJwtCanOnlyManageOwnListings() throws Exception {
        var owner = users.findByEmail("owner@spacehub.invalid");
        String bearer = "Bearer " + tokens.generateToken(owner);
        mvc.perform(get("/properties/owner/" + owner.getId()).header("Authorization", bearer))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/requests/my/9999").header("Authorization", bearer)).andExpect(status().isForbidden());
        mvc.perform(get("/users").header("Authorization", bearer)).andExpect(status().isForbidden());
    }

    @Test void startsAndServesSyntheticData() throws Exception {
        assertEquals(3, properties.count());
        seed.run(null);
        assertEquals(1, users.count());
        assertEquals(3, properties.count());
        mvc.perform(get("/healthz")).andExpect(status().isOk());
        mvc.perform(get("/properties/approved")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/requests")).andExpect(status().isForbidden());
    }
}
