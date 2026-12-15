package com.vincu.core_services.users.service;

import com.vincu.core_services.users.dto.ValidateDniResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ApiPeruDniServiceTest {

    @Test
    void validatesMatchingDniAndCachesResult() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.apiperu.pe");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.apiperu.pe/dni"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                .andExpect(content().json("{\"dni\":\"27427864\"}"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "message": "exito",
                          "data": {
                            "numero": "27427864",
                            "nombres": "JOSE PEDRO",
                            "apellido_paterno": "CASTILLO",
                            "apellido_materno": "TERRONES",
                            "nombre_completo": "CASTILLO TERRONES, JOSE PEDRO"
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        ApiPeruDniService service = new ApiPeruDniService(builder.build(), "test-token");

        ValidateDniResponse match = service.checkDniAndIdentity("27427864", "José Pedro", "Castillo", "Terrones");
        assertThat(match.valid()).isTrue();
        assertThat(match.identityMatches()).isTrue();

        // Uses cached lookup without hitting API Perú again
        ValidateDniResponse mismatch = service.checkDniAndIdentity("27427864", "Juan", "Castillo", "Terrones");
        assertThat(mismatch.valid()).isTrue();
        assertThat(mismatch.identityMatches()).isFalse();

        assertThatThrownBy(() -> service.assertValidDniAndIdentity("27427864", "Juan", "Castillo", "Terrones"))
                .isInstanceOf(DniValidationException.class)
                .hasMessage("Los nombres y apellidos ingresados no coinciden con los datos del DNI.");

        server.verify();
    }

    @Test
    void rejectsNonExistentDni() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.apiperu.pe");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.apiperu.pe/dni"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"success\":false,\"message\":\"No se encontró DNI\"}"));

        ApiPeruDniService service = new ApiPeruDniService(builder.build(), "test-token");

        ValidateDniResponse response = service.checkDniAndIdentity("99999999", "Ana", "Lopez", "Perez");
        assertThat(response.valid()).isFalse();
        assertThat(response.identityMatches()).isFalse();
        assertThat(response.message()).isEqualTo("El DNI ingresado no es correcto.");

        server.verify();
    }
}
