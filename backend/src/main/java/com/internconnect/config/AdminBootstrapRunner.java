package com.internconnect.config;

import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private final UserRepository userRepo;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminBootstrapRunner(
            UserRepository userRepo,
            PasswordEncoder encoder,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password
    ) {
        this.userRepo = userRepo;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (userRepo.countByRole(User.Role.ADMIN) > 0) {
            return;
        }
        User admin = new User();
        admin.setFullName("Platform Administrator");
        admin.setEmail(email.trim().toLowerCase());
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole(User.Role.ADMIN);
        admin.setEmailVerified(true);
        userRepo.save(admin);
        log.info("Bootstrapped initial ADMIN account from environment variable: {}", admin.getEmail());
    }
}
