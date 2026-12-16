package com.akiratochiro.life_and_money_api.card;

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

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/cards")
public class CardController {

    private final CardService service;

    public CardController(CardService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "listCards", summary = "Os cartões, com o limite usado e a fatura atual de cada um")
    public List<CardResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createCard", summary = "Cadastra um cartão de crédito")
    public CardResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CardRequest request) {
        return service.create(CurrentUser.id(jwt), request);
    }

    @PutMapping("/{cardId}")
    @Operation(operationId = "updateCard", summary = "Muda os dados do cartão")
    public CardResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId, @Valid @RequestBody CardRequest request) {
        return service.update(CurrentUser.id(jwt), cardId, request);
    }

    @PostMapping("/{cardId}/archive")
    @Operation(operationId = "archiveCard", summary = "Arquiva o cartão: sem compras novas, com o histórico")
    public CardResponse archive(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId) {
        return service.archive(CurrentUser.id(jwt), cardId, true);
    }

    @PostMapping("/{cardId}/unarchive")
    @Operation(operationId = "unarchiveCard", summary = "Reativa o cartão")
    public CardResponse unarchive(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId) {
        return service.archive(CurrentUser.id(jwt), cardId, false);
    }

    @DeleteMapping("/{cardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCard", summary = "Exclui o cartão sem compras nem pagamentos (409 se tiver)")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId) {
        service.delete(CurrentUser.id(jwt), cardId);
    }

    @GetMapping("/{cardId}/invoices")
    @Operation(operationId = "listCardInvoices", summary = "As faturas do cartão, da primeira à última parcela, com a atual")
    public List<CardInvoiceSummary> invoices(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId) {
        return service.invoices(CurrentUser.id(jwt), cardId);
    }

    @GetMapping("/{cardId}/invoices/{month}")
    @Operation(operationId = "getCardInvoice", summary = "Uma fatura: itens, parcelas e pagamentos")
    public CardInvoiceResponse invoice(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId, @PathVariable YearMonth month) {
        return service.invoice(CurrentUser.id(jwt), cardId, month);
    }

    @PostMapping("/{cardId}/invoices/{month}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "payCardInvoice", summary = "Paga a fatura, toda ou em parte; o valor sai do saldo atual")
    public CardInvoiceResponse pay(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId, @PathVariable YearMonth month,
                               @Valid @RequestBody CardInvoicePaymentRequest request) {
        return service.pay(CurrentUser.id(jwt), cardId, month, request);
    }

    @DeleteMapping("/{cardId}/invoices/{month}/payments/{paymentId}")
    @Operation(operationId = "deleteCardInvoicePayment", summary = "Desfaz um pagamento de fatura")
    public CardInvoiceResponse deletePayment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long cardId, @PathVariable YearMonth month,
                                         @PathVariable Long paymentId) {
        return service.deletePayment(CurrentUser.id(jwt), cardId, month, paymentId);
    }
}
