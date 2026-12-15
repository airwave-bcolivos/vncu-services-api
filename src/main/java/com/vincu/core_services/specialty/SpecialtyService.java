package com.vincu.core_services.specialty;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Collator;
import java.text.Normalizer;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SpecialtyService {
    private final SpecialtyRepository specialties;

    public record Specialty(UUID id, String code, String name, boolean active) {}
    public enum Deletion { DELETED, DEACTIVATED }

    public List<Specialty> listActive() {
        return sorted(specialties.findByActiveTrue());
    }

    public List<Specialty> listAll() {
        return sorted(specialties.findAll());
    }

    @Transactional
    public Specialty create(String rawName) {
        String name = validateName(rawName, null);
        return save(new TradeSpecialty(uniqueCode(name), name, nameKey(name)));
    }

    @Transactional
    public Specialty update(UUID id, String rawName, Boolean active) {
        var specialty = getForUpdate(id);
        String name = validateName(rawName, id);
        specialty.update(name, nameKey(name), active);
        return save(specialty);
    }

    @Transactional
    public Deletion deleteOrDeactivate(UUID id) {
        var specialty = getForUpdate(id);
        if (specialties.hasReferences(specialty.getCode().toLowerCase(Locale.ROOT),
                specialty.getNameKey())) {
            specialty.deactivate();
            return Deletion.DEACTIVATED;
        }
        specialties.delete(specialty);
        return Deletion.DELETED;
    }

    // El bloqueo compartido se conserva hasta terminar el registro o la publicación.
    @Transactional(propagation = Propagation.MANDATORY)
    public Specialty requireActive(String value) {
        String normalized = normalize(value);
        return specialties.lockByCode(normalized.toUpperCase(Locale.ROOT))
                .or(() -> specialties.lockByNameKey(nameKey(normalized)))
                .filter(TradeSpecialty::isActive)
                .map(SpecialtyService::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona un oficio activo del catálogo."));
    }

    public String resolveCode(String value) {
        return find(value).map(TradeSpecialty::getCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "El oficio no existe."));
    }

    public String displayName(String value) {
        return find(value).map(TradeSpecialty::getName).orElse(value);
    }

    public Map<String, String> displayNames(Collection<String> codes) {
        if (codes.isEmpty()) return Map.of();
        return specialties.findByCodeIn(codes).stream()
                .collect(Collectors.toMap(TradeSpecialty::getCode, TradeSpecialty::getName));
    }

    private Optional<TradeSpecialty> find(String value) {
        String normalized = normalize(value);
        return specialties.findByCode(normalized.toUpperCase(Locale.ROOT))
                .or(() -> specialties.findByNameKey(nameKey(normalized)));
    }

    private String validateName(String value, UUID currentId) {
        String name = normalize(value);
        if (name.isEmpty() || name.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa un nombre de hasta 100 caracteres.");
        }
        if (usedByOther(specialties.findByNameKey(nameKey(name)), currentId)
                || usedByOther(specialties.findByCode(name.toUpperCase(Locale.ROOT)), currentId)) {
            throw conflict();
        }
        return name;
    }

    private boolean usedByOther(Optional<TradeSpecialty> match, UUID currentId) {
        return match.filter(specialty -> !specialty.getId().equals(currentId)).isPresent();
    }

    private String uniqueCode(String name) {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
        if (base.isEmpty()) base = "OFICIO";
        if (base.length() > 100) base = base.substring(0, 100);
        if (specialties.findByCode(base).isEmpty() && specialties.findByNameKey(nameKey(base)).isEmpty()) {
            return base;
        }
        return base.substring(0, Math.min(67, base.length())) + "_" + UUID.randomUUID().toString()
                .replace("-", "").toUpperCase(Locale.ROOT);
    }

    private Specialty save(TradeSpecialty specialty) {
        try {
            return toResponse(specialties.saveAndFlush(specialty));
        } catch (DataIntegrityViolationException ex) {
            throw conflict();
        }
    }

    private TradeSpecialty getForUpdate(UUID id) {
        return specialties.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El oficio ya no existe."));
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un oficio con ese nombre o código.");
    }

    private static String normalize(String value) {
        return value == null ? "" : Normalizer.normalize(value, Normalizer.Form.NFC)
                .replaceAll("(?U)\\s+", " ").strip();
    }

    private static String nameKey(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static List<Specialty> sorted(List<TradeSpecialty> rows) {
        Collator alphabet = Collator.getInstance(Locale.forLanguageTag("es-PE"));
        return rows.stream().sorted(Comparator.comparing(TradeSpecialty::getName, alphabet)
                        .thenComparing(TradeSpecialty::getCode))
                .map(SpecialtyService::toResponse).toList();
    }

    private static Specialty toResponse(TradeSpecialty specialty) {
        return new Specialty(specialty.getId(), specialty.getCode(), specialty.getName(), specialty.isActive());
    }
}
