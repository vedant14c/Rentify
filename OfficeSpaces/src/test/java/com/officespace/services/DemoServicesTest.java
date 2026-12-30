package com.officespace.services;

import com.officespace.daos.*;
import com.officespace.entities.*;
import com.officespace.security.AuthenticatedUserService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.util.ReflectionTestUtils.setField;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DemoServicesTest {
    @Test void freshSchemaOnly() {
        var users = mock(UserDao.class);
        var properties = mock(PropertyDao.class);
        var db = mock(JdbcTemplate.class);
        var seed = new DemoSeed(users, properties, mock(PasswordEncoder.class), db);
        setField(seed, "ownerPassword", "");
        setField(seed, "adminPassword", "");
        when(db.queryForObject("SELECT DATABASE()", String.class)).thenReturn("other", "spacehub_demo");
        assertThrows(IllegalStateException.class, () -> seed.run(null));
        verifyNoInteractions(users, properties);
        when(users.count()).thenReturn(0L, 1L);
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            assertEquals("owner@spacehub.invalid", u.getEmail());
            u.setId(1);
            return u;
        });
        seed.run(null);
        seed.run(null);
        verify(users).save(any(User.class));
        verify(properties, times(3)).save(argThat(p -> p.getOwnerId() == 1 && p.getIsApproved()));
    }

    @Test void noKeySearchIsLocalAndApprovedOnly() {
        var dao = mock(PropertyDao.class);
        var p = new Property();
        p.setCity("Pune");
        p.setIsApproved(true);
        var pending = new Property();
        pending.setCity("Pune");
        when(dao.findAll()).thenReturn(List.of(p, pending));
        var search = new SmartSearchServiceImpl(dao);
        assertEquals(List.of(p), search.search("pune"));
        assertTrue(search.search("mumbai").isEmpty());
    }

    @Test void anonymousCannotDeleteOrReadPending() {
        var dao = mock(PropertyDao.class);
        var service = new PropertyServiceImpl(mock(UserDao.class), mock(AuthenticatedUserService.class));
        setField(service, "propertyDao", dao);
        when(dao.findById(3)).thenReturn(Optional.of(new Property()));
        assertNull(service.getPropertyById(3));
        assertThrows(AccessDeniedException.class, () -> service.deleteProperty(3));
        verify(dao, never()).deleteById(anyInt());
    }

    @Test void rejectUnsafeUploadsAndLivePayments() {
        assertThrows(IllegalArgumentException.class, () -> PropertyImageServiceImpl.imageType("<svg>".getBytes()));
        var payments = mock(PaymentServiceImpl.class, CALLS_REAL_METHODS);
        setField(payments, "keyId", "rzp_live_invalid");
        assertThrows(IllegalStateException.class, () -> payments.createOrder(1, 2));
        assertThrows(IllegalStateException.class, () -> payments.verifyPayment(null));
    }

    @Test void brevoUsesHttpsWithServerKey() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var email = new EmailServiceImpl();
        setField(email, "http", builder.build());
        setField(email, "provider", "brevo");
        setField(email, "apiKey", "mock");
        setField(email, "sender", "sender@example.invalid");
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
            .andExpect(header("api-key", "mock"))
            .andExpect(jsonPath("$.textContent").value("body")).andRespond(withSuccess());
        email.sendEmail("receiver@example.invalid", "subject", "body");
        server.verify();
    }

    @Test void cloudinarySignsUploadWithoutIncludingSecret() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var cloud = new CloudImages("demo", "mock", "private-sentinel");
        setField(cloud, "http", builder.build());
        server.expect(requestTo("https://api.cloudinary.com/v1_1/demo/image/upload"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("signature")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("private-sentinel"))))
            .andRespond(withServerError());
        assertThrows(IllegalStateException.class, () -> cloud.upload(new byte[]{1}, "png"));
        server.verify();
    }
}
