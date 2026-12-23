package app.web;

import app.domain.InvalidDataException;
import app.domain.RuleViolationException;
import app.security.AccountRepository;
import app.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final CurrentUser user;

    public AuthController(AccountRepository accounts, PasswordEncoder encoder, CurrentUser user) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.user = user;
    }

    public record Registration(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,50}") String login,
            @NotBlank @Size(min = 8, max = 72) String password) {}

    public record Profile(String login, String role) {}

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile register(@Valid @RequestBody Registration request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidDataException("пароль не должен превышать 72 байта");
        }
        String login = request.login().toLowerCase(Locale.ROOT);
        if (accounts.register(login, encoder.encode(request.password())) == 0) {
            throw new RuleViolationException("логин уже занят");
        }
        return new Profile(login, "USER");
    }

    @GetMapping("/me")
    public Profile me() {
        return new Profile(user.login(), user.isAdmin() ? "ADMIN" : "USER");
    }
}
