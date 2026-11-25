package it.sga.sicurezza;

import it.sga.config.SgaProperties;
import it.sga.tenant.TenantFilter;
import it.sga.tenant.TenantRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

import java.time.Clock;

/**
 * Sicurezza delle API: senza stato, con token Bearer (nessun cookie, nessuna sessione HTTP),
 * così qualunque client, non solo il frontend attuale, può usare le API allo stesso modo.
 * <p>
 * Catena: CORS (filtro servlet esterno) → {@link AutenticazioneFilter} → {@link TenantFilter}
 * → {@link RegistroOperazioniFilter} → autorizzazione ({@link AutorizzazioneRichieste}).
 * I filtri sono creati qui e non come bean, per non essere registrati due volte come filtri servlet.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** BCrypt con prefisso {@code {bcrypt}}: in futuro si può cambiare algoritmo senza invalidare le password. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain api(HttpSecurity http, AutenticazioneService autenticazione,
                                   SgaProperties properties, TenantRepository tenantRepository,
                                   RegistroAttivita registro, Licenze licenze) throws Exception {
        var filtroAutenticazione = new AutenticazioneFilter(autenticazione);
        var filtroTenant = new TenantFilter(properties, tenantRepository);
        var filtroRegistro = new RegistroOperazioniFilter(registro);

        http.csrf(c -> c.disable())
                .httpBasic(h -> h.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .requestCache(r -> r.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(RisposteSicurezza::nonAutenticato)
                        .accessDeniedHandler(RisposteSicurezza::permessoNegato))
                .addFilterBefore(filtroAutenticazione, AnonymousAuthenticationFilter.class)
                .addFilterAfter(filtroTenant, AutenticazioneFilter.class)
                .addFilterAfter(filtroRegistro, TenantFilter.class)
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/api/**").access(new AutorizzazioneRichieste(licenze))
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
                        .permitAll()
                        .anyRequest().denyAll());
        return http.build();
    }
}
