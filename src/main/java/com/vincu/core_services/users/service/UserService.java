package com.vincu.core_services.users.service;

import lombok.extern.log4j.Log4j2;

import com.vincu.core_services.specialty.SpecialtyService;
import com.vincu.core_services.users.domain.ClientProfile;
import com.vincu.core_services.users.domain.DocumentType;
import com.vincu.core_services.users.domain.TechnicianProfile;
import com.vincu.core_services.users.domain.User;
import com.vincu.core_services.users.dto.ClientRegisterRequest;
import com.vincu.core_services.users.dto.TechnicianRegisterRequest;
import com.vincu.core_services.users.dto.ValidateDniRequest;
import com.vincu.core_services.users.dto.ValidateDniResponse;
import com.vincu.core_services.users.repository.ClientProfileRepository;
import com.vincu.core_services.users.repository.DocumentRepository;
import com.vincu.core_services.users.repository.TechnicianProfileRepository;
import com.vincu.core_services.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Log4j2
public class UserService {

    private final UserRepository userRepository;
    private final ClientProfileRepository clientProfileRepository;
    private final TechnicianProfileRepository technicianProfileRepository;
    private final DocumentRepository documentRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApiPeruDniService apiPeruDniService;
    private final SpecialtyService specialties;

    public ValidateDniResponse validateDni(ValidateDniRequest request) {
        return apiPeruDniService.checkDniAndIdentity(
                request.dni(),
                request.names(),
                request.lastname(),
                request.secondLastname()
        );
    }

    @Transactional
    public void registerClient(ClientRegisterRequest request) {
        validateEmail(request.email());
        DocumentType docType = getDocumentType(request.documentTypeCode());
        validateDocumentForRegistration(
                docType,
                request.documentId(),
                request.names(),
                request.lastname(),
                request.secondLastname()
        );

        User user = new User();
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("CLIENT");
        //user = userRepository.save(user);

        ClientProfile profile = new ClientProfile();
        profile.setUser(user);
        profile.setNames(request.names());
        profile.setLastname(request.lastname());
        profile.setSecondLastname(request.secondLastname());
        profile.setDocumentType(docType);
        profile.setDocumentId(request.documentId());
        profile.setPhoneNumber(request.phoneNumber());
        profile.setAddress(request.address());
        clientProfileRepository.save(profile);
    }

    @Transactional
    public void registerTechnician(TechnicianRegisterRequest request) {
        // 1. Reutilizamos las validaciones privadas
        validateEmail(request.email());
        DocumentType docType = getDocumentType(request.documentTypeCode());
        validateDocumentForRegistration(
                docType,
                request.documentId(),
                request.names(),
                request.lastname(),
                request.secondLastname()
        );

        String specialtyCode = specialties.requireActive(request.specialty()).code();

        // 2. Crear usuario base con rol específico
        User user = new User();
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("TECHNICIAN"); // Rol estricto para el maestro
        user = userRepository.save(user);

        // 3. Crear el perfil del técnico
        TechnicianProfile profile = new TechnicianProfile();
        profile.setUser(user);
        profile.setNames(request.names());
        profile.setLastname(request.lastname());
        profile.setSecondLastname(request.secondLastname());
        profile.setDocumentType(docType);
        profile.setDocumentId(request.documentId());
        profile.setSpecialty(specialtyCode);
        profile.setBioDescription(request.bioDescription()); // Campo exclusivo

        technicianProfileRepository.save(profile);
    }

    private void validateEmail(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("El correo ya se encuentra registrado.");
        }
    }

    private DocumentType getDocumentType(String documentTypeCode) {
        return documentRepository.findByCode(documentTypeCode)
                .orElseThrow(() -> new IllegalArgumentException("Tipo de documento no válido."));
    }

    private void validateDocumentForRegistration(
            DocumentType docType,
            String documentId,
            String names,
            String lastname,
            String secondLastname) {
        if ("DNI".equalsIgnoreCase(docType.getCode())) {
            apiPeruDniService.assertValidDniAndIdentity(documentId, names, lastname, secondLastname);
        }
    }
}
