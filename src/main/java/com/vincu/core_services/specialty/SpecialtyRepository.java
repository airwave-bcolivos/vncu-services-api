package com.vincu.core_services.specialty;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpecialtyRepository extends JpaRepository<TradeSpecialty, UUID> {
    List<TradeSpecialty> findByActiveTrue();

    Optional<TradeSpecialty> findByCode(String code);

    Optional<TradeSpecialty> findByNameKey(String nameKey);

    List<TradeSpecialty> findByCodeIn(Collection<String> codes);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TradeSpecialty s where s.id = :id")
    Optional<TradeSpecialty> findByIdForUpdate(UUID id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from TradeSpecialty s where s.code = :code")
    Optional<TradeSpecialty> lockByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from TradeSpecialty s where s.nameKey = :nameKey")
    Optional<TradeSpecialty> lockByNameKey(String nameKey);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM technician_profiles WHERE
                       LOWER(TRANSLATE(TRIM(specialty), 'ÁÉÍÓÚÜÑ', 'áéíóúüñ')) IN (:code, :name))
                OR EXISTS (SELECT 1 FROM job_offers WHERE
                       LOWER(TRANSLATE(TRIM(specialty), 'ÁÉÍÓÚÜÑ', 'áéíóúüñ')) IN (:code, :name))
            """, nativeQuery = true)
    boolean hasReferences(String code, String name);
}
