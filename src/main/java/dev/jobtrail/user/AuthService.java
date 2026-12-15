package dev.jobtrail.user;

import dev.jobtrail.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    /** Compared against when the email is unknown, so login timing doesn't reveal which emails exist. */
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    public TokenResponse register(AuthRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) throw emailTaken();
        try {
            AppUser user = users.saveAndFlush(new AppUser(email, encoder.encode(req.password())));
            return TokenResponse.bearer(jwt.issue(user));
        } catch (DataIntegrityViolationException e) { // lost a race with a concurrent registration
            throw emailTaken();
        }
    }

    public TokenResponse login(AuthRequest req) {
        AppUser user = users.findByEmail(normalize(req.email())).orElse(null);
        boolean ok = encoder.matches(req.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !ok) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return TokenResponse.bearer(jwt.issue(user));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static AuthException emailTaken() {
        return new AuthException(HttpStatus.CONFLICT, "Email is already registered");
    }
}
