package com.akiratochiro.life_and_money_api.companyreserve;

import com.akiratochiro.life_and_money_api.shared.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/companies/{companyId}/reserves")
public class CompanyReserveController {

    private final CompanyReserveService service;

    public CompanyReserveController(CompanyReserveService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "listCompanyReserves", summary = "As reservas da empresa, com o guardado de cada uma")
    public List<CompanyReserveResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId) {
        return service.list(CurrentUser.id(jwt), companyId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createCompanyReserve", summary = "Cria uma reserva")
    public CompanyReserveResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId,
                                         @Valid @RequestBody CompanyReserveRequest request) {
        return service.create(CurrentUser.id(jwt), companyId, request);
    }

    @PutMapping("/{reserveId}")
    @Operation(operationId = "updateCompanyReserve", summary = "Muda nome, alvo ou prazo da reserva")
    public CompanyReserveResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId, @PathVariable Long reserveId,
                                         @Valid @RequestBody CompanyReserveRequest request) {
        return service.update(CurrentUser.id(jwt), companyId, reserveId, request);
    }

    @DeleteMapping("/{reserveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCompanyReserve", summary = "Exclui a reserva e os movimentos; o guardado volta ao disponível")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId, @PathVariable Long reserveId) {
        service.delete(CurrentUser.id(jwt), companyId, reserveId);
    }

    @GetMapping("/{reserveId}/movements")
    @Operation(operationId = "listReserveMovements", summary = "Aportes e resgates da reserva, do mais recente ao mais antigo")
    public List<ReserveMovementResponse> movements(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId,
                                                   @PathVariable Long reserveId) {
        return service.movements(CurrentUser.id(jwt), companyId, reserveId);
    }

    @PostMapping("/{reserveId}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "moveCompanyReserve", summary = "Guarda na reserva ou resgata dela")
    public CompanyReserveResponse move(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId, @PathVariable Long reserveId,
                                       @Valid @RequestBody ReserveMovementRequest request) {
        return service.move(CurrentUser.id(jwt), companyId, reserveId, request);
    }

    @DeleteMapping("/{reserveId}/movements/{movementId}")
    @Operation(operationId = "deleteReserveMovement", summary = "Desfaz um aporte ou resgate")
    public CompanyReserveResponse deleteMovement(@AuthenticationPrincipal Jwt jwt, @PathVariable Long companyId,
                                                 @PathVariable Long reserveId, @PathVariable Long movementId) {
        return service.deleteMovement(CurrentUser.id(jwt), companyId, reserveId, movementId);
    }
}
