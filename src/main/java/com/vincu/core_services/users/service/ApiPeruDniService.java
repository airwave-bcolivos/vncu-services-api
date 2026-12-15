package com.vincu.core_services.users.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.vincu.core_services.users.dto.ValidateDniResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
@Log4j2
public class ApiPeruDniService {

    private static final Pattern DNI_PATTERN = Pattern.compile("^[0-9]{8}$");
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final int MAX_CACHE_SIZE = 500;

    private final RestClient restClient;
    private final String apiToken;
    private final Map<String, CachedLookup> lookupCache = new ConcurrentHashMap<>();

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ApiPeruDniResponse(
            boolean success,
            String message,
            ApiPeruDniData data
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ApiPeruDniData(
            String numero,
            String nombres,
            @JsonProperty("apellido_paterno") String apellidoPaterno,
            @JsonProperty("apellido_materno") String apellidoMaterno,
            @JsonProperty("nombre_completo") String nombreCompleto
    ) {
    }

    private record CachedLookup(ApiPeruDniData data, Instant expiresAt) {
        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }
    }

    @Autowired
    public ApiPeruDniService(
            @Value("${app.apiperu.base-url:https://api.apiperu.pe}") String baseUrl,
            @Value("${app.apiperu.token:}") String apiToken) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
        this.apiToken = apiToken == null ? "" : apiToken.trim();
    }

    ApiPeruDniService(RestClient restClient, String apiToken) {
        this.restClient = restClient;
        this.apiToken = apiToken == null ? "" : apiToken.trim();
    }

    /**
     * Validates a DNI against API Perú and checks whether the supplied names and lastnames match.
     */
    public ValidateDniResponse checkDniAndIdentity(
            String rawDni,
            String names,
            String lastname,
            String secondLastname) {
        String dni = rawDni == null ? "" : rawDni.trim();
        if (!DNI_PATTERN.matcher(dni).matches()) {
            return new ValidateDniResponse(false, false, "El DNI debe tener exactamente 8 dígitos numéricos.");
        }

        ApiPeruDniData person = lookupDni(dni);
        if (person == null) {
            return new ValidateDniResponse(false, false, "El DNI ingresado no es correcto.");
        }

        if (isBlank(names) && isBlank(lastname) && isBlank(secondLastname)) {
            return new ValidateDniResponse(
                    true,
                    false,
                    "El DNI es válido. Completa tus nombres y apellidos para verificar coincidencia."
            );
        }

        if (!matchesIdentity(person, names, lastname, secondLastname)) {
            return new ValidateDniResponse(
                    true,
                    false,
                    "Los nombres y apellidos ingresados no coinciden con los datos del DNI."
            );
        }

        return new ValidateDniResponse(true, true, "DNI y nombres verificados correctamente.");
    }

    /**
     * Enforces DNI existence and name/lastname match during registration, throwing on mismatch or error.
     */
    public void assertValidDniAndIdentity(
            String rawDni,
            String names,
            String lastname,
            String secondLastname) {
        ValidateDniResponse result = checkDniAndIdentity(rawDni, names, lastname, secondLastname);
        if (!result.valid() || !result.identityMatches()) {
            throw new DniValidationException(HttpStatus.BAD_REQUEST, result.message());
        }
    }

    private ApiPeruDniData lookupDni(String dni) {
        CachedLookup cached = lookupCache.get(dni);
        if (cached != null && !cached.isExpired()) {
            return cached.data();
        }
        if (cached != null) {
            lookupCache.remove(dni, cached);
        }

        if (apiToken.isBlank()) {
            throw new DniValidationException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de validación de DNI no está configurado en el servidor."
            );
        }

        try {
            ApiPeruDniResponse response = restClient.post()
                    .uri("/dni")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiToken)
                    .body(Map.of("dni", dni))
                    .retrieve()
                    .body(ApiPeruDniResponse.class);

            ApiPeruDniData person = (response != null && response.success()) ? response.data() : null;
            cacheResult(dni, person);
            return person;
        } catch (HttpClientErrorException ex) {
            int code = ex.getStatusCode().value();
            if (code == HttpStatus.NOT_FOUND.value()) {
                cacheResult(dni, null);
                return null;
            }
            if (code == HttpStatus.BAD_REQUEST.value()) {
                throw new DniValidationException(HttpStatus.BAD_REQUEST, "El DNI ingresado no es correcto.");
            }
            if (code == HttpStatus.UNAUTHORIZED.value() || code == HttpStatus.FORBIDDEN.value()) {
                log.error("Error de autenticación con API Perú (HTTP {}): verifica app.apiperu.token", code);
                throw new DniValidationException(
                        HttpStatus.BAD_GATEWAY,
                        "No se pudo autenticar con el servicio de validación de DNI."
                );
            }
            if (code == HttpStatus.TOO_MANY_REQUESTS.value()) {
                log.warn("Límite de consultas alcanzado en API Perú (HTTP 429)");
                throw new DniValidationException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Se superó el límite de consultas para validar DNI. Intenta más tarde."
                );
            }
            log.warn("Error HTTP {} al consultar DNI en API Perú: {}", code, ex.getMessage());
            throw new DniValidationException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo validar el DNI en este momento. Intenta nuevamente."
            );
        } catch (RestClientException ex) {
            log.warn("Error de conexión al consultar API Perú: {}", ex.getMessage());
            throw new DniValidationException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo conectar con el servicio de validación de DNI. Intenta nuevamente."
            );
        }
    }

    private void cacheResult(String dni, ApiPeruDniData data) {
        if (lookupCache.size() >= MAX_CACHE_SIZE) {
            lookupCache.entrySet().removeIf(entry -> entry.getValue().isExpired());
            if (lookupCache.size() >= MAX_CACHE_SIZE) {
                lookupCache.clear();
            }
        }
        lookupCache.put(dni, new CachedLookup(data, Instant.now().plus(CACHE_TTL)));
    }

    private static boolean matchesIdentity(
            ApiPeruDniData person,
            String names,
            String lastname,
            String secondLastname) {
        String apiNames = normalizeText(person.nombres());
        String apiLastname = normalizeText(person.apellidoPaterno());
        String apiSecondLastname = normalizeText(person.apellidoMaterno());

        String inputNames = normalizeText(names);
        String inputLastname = normalizeText(lastname);
        String inputSecondLastname = normalizeText(secondLastname);

        if (apiNames.isEmpty() || !apiNames.equals(inputNames)) {
            return false;
        }
        if (apiLastname.isEmpty() || !apiLastname.equals(inputLastname)) {
            return false;
        }
        if (!apiSecondLastname.isEmpty()) {
            return apiSecondLastname.equals(inputSecondLastname);
        }
        return inputSecondLastname.isEmpty();
    }

    private static String normalizeText(String value) {
        if (value == null) {
            return "";
        }
        String collapsed = MULTI_SPACE.matcher(value.trim()).replaceAll(" ");
        String decomposed = Normalizer.normalize(collapsed, Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("").toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
