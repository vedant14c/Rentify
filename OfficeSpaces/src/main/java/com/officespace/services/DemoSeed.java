package com.officespace.services;

import com.officespace.daos.*;
import com.officespace.entities.*;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
@ConditionalOnProperty(name="DEMO_SEED", havingValue="true")
public class DemoSeed implements ApplicationRunner {
    private final UserDao users;
    private final PropertyDao properties;
    private final PasswordEncoder encoder;
    private final org.springframework.jdbc.core.JdbcTemplate database;

    @Value("${DEMO_ADMIN_PASSWORD:}") private String adminPassword;
    @Value("${DEMO_OWNER_PASSWORD:}") private String ownerPassword;

    public DemoSeed(UserDao users, PropertyDao properties, PasswordEncoder encoder,
                    org.springframework.jdbc.core.JdbcTemplate database) {
        this.users = users;
        this.properties = properties;
        this.encoder = encoder;
        this.database = database;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!"spacehub_demo".equals(database.queryForObject("SELECT DATABASE()", String.class)))
            throw new IllegalStateException("Seeding requires the dedicated demo schema");
        if (users.count() != 0 || properties.count() != 0) return;
        for (String table : database.query("SHOW TABLES", (row, index) -> row.getString(1))) {
            if (!table.matches("[a-zA-Z0-9_]+")) throw new IllegalStateException("Unexpected demo table");
            if (!database.queryForList("SELECT 1 FROM `" + table + "` LIMIT 1", Integer.class).isEmpty()) return;
        }
        User owner = account(Role.OWNER, ownerPassword);
        if (!adminPassword.isBlank()) account(Role.ADMIN, adminPassword);
        listing(owner, "Demo Garden Studio", "Apartment", "Pune", 18000, 650);
        listing(owner, "Demo Park Workspace", "Office", "Mumbai", 32000, 900);
        listing(owner, "Demo Terrace House", "House", "Bengaluru", 24000, 1200);
    }

    private User account(Role role, String password) {
        if (!password.isBlank() && password.length() < 16)
            throw new IllegalStateException("Use at least 16 characters for demo credentials");
        User user = new User();
        user.setName("Demo " + role.name());
        user.setEmail(role.name().toLowerCase(java.util.Locale.ROOT) + "@spacehub.invalid");
        user.setPassword(encoder.encode(password.isBlank() ? UUID.randomUUID().toString() : password));
        user.setRole(role);
        user.setIsActive(true);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(user.getCreatedAt());
        return users.save(user);
    }

    private void listing(User owner, String title, String type, String city, double price, double area) {
        Property p = new Property();
        p.setOwnerId(owner.getId());
        p.setTitle(title);
        p.setDescription("Fictional demo listing. No real rental is offered.");
        p.setAddress("Demo Lane");
        p.setPropertyType(type);
        p.setCity(city);
        p.setState(city.equals("Bengaluru") ? "Karnataka" : "Maharashtra");
        p.setPrice(price);
        p.setPriceUnit("MONTH");
        p.setListingType("RENT");
        p.setAreaSqft(area);
        p.setBookingMode(type.equals("Office") ? BookingMode.INSTANT : BookingMode.REQUEST);
        p.setCapacity(4);
        p.setIsApproved(true);
        p.setApprovalStatus("APPROVED");
        p.setStatus("AVAILABLE");
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(p.getCreatedAt());
        properties.save(p);
    }
}
