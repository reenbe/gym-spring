package app.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Locale;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService accounts(AccountRepository repository, PasswordEncoder encoder,
                                @Value("${GYM_ADMIN_PASSWORD:}") String password) {
        String adminHash = password.isBlank() ? null : encoder.encode(password);
        return login -> {
            Account account = repository.findById(login.toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new UsernameNotFoundException("Неизвестный логин"));
            String hash = account.getLogin().equals("admin") ? adminHash : account.getPasswordHash();
            if (hash == null) {
                throw new UsernameNotFoundException("Учётная запись отключена");
            }
            return User.withUsername(account.getLogin()).password(hash).roles(account.getRole()).build();
        };
    }

    @Bean
    CurrentUser currentUser() {
        return new CurrentUser() {
            private Authentication authentication() {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof User)) {
                    throw new AuthenticationCredentialsNotFoundException("Требуется вход");
                }
                return auth;
            }

            public String login() {
                return authentication().getName();
            }

            public boolean isAdmin() {
                return authentication().getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
            }
        };
    }

    @Bean
    @ConditionalOnWebApplication
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(logout -> logout.disable())
                // Браузер делает CORS preflight для DELETE и JSON. CORS не разрешён.
                .csrf(csrf -> csrf.ignoringRequestMatchers(request ->
                        "DELETE".equals(request.getMethod()) || isJson(request.getContentType())))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/ping").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/register").permitAll()
                        .requestMatchers(HttpMethod.POST, "/sessions").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/sessions/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/sessions/*").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    private static boolean isJson(String type) {
        return type != null && MediaType.APPLICATION_JSON_VALUE.equalsIgnoreCase(type.split(";", 2)[0].trim());
    }
}
