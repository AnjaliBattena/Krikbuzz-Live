package com.krikbuzz.krikbuzz;

import com.krikbuzz.krikbuzz.auth.User;
import com.krikbuzz.krikbuzz.auth.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
@EnableScheduling
public class KrikbuzzApplication {

    public static void main(String[] args) {
        SpringApplication.run(KrikbuzzApplication.class, args);
    }

    @Bean
    CommandLineRunner createAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_EMAIL}") String adminEmail,
            @Value("${ADMIN_PASSWORD}") String adminPassword) {

        return args -> {
            String email = adminEmail.trim().toLowerCase();

            User admin = userRepository.findByEmail(email)
                    .orElseGet(User::new);

            admin.setEmail(email);
            admin.setName("BATTENA ANJALI");
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole("ADMIN");

            userRepository.save(admin);

            System.out.println("ADMIN_ACCOUNT_READY");
        };
    }
}