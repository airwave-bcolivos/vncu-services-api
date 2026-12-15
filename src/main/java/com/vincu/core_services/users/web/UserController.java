package com.vincu.core_services.users.web;

import lombok.extern.log4j.Log4j2;

import com.vincu.core_services.users.dto.ClientRegisterRequest;
import com.vincu.core_services.users.dto.TechnicianRegisterRequest;
import com.vincu.core_services.users.dto.ValidateDniRequest;
import com.vincu.core_services.users.dto.ValidateDniResponse;
import com.vincu.core_services.users.service.DniValidationException;
import com.vincu.core_services.users.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Log4j2
public class UserController {

    private final UserService userService;

    @PostMapping("/validate-dni")
    public ResponseEntity<ValidateDniResponse> validateDni(@Valid @RequestBody ValidateDniRequest request) {
        log.info("Execution -> UserController.validateDni");
        return ResponseEntity.ok(userService.validateDni(request));
    }

    @PostMapping("/register/client")
    public ResponseEntity<Void> registerClient(@Valid @RequestBody ClientRegisterRequest request) {
        log.info("Execution -> UserController.registerClient");
        userService.registerClient(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/register/technician")
    public ResponseEntity<Void> registerTechnician(@Valid @RequestBody TechnicianRegisterRequest request) {
        log.info("Execution -> UserController.registerTechnician");
        userService.registerTechnician(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @ExceptionHandler(DniValidationException.class)
    public ResponseEntity<Map<String, String>> handleDniValidation(DniValidationException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

}
