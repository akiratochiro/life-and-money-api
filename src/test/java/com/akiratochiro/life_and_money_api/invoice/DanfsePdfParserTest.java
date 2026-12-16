package com.akiratochiro.life_and_money_api.invoice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DanfsePdfParserTest {

    @Test
    void readsEveryFieldFromTheCellBelowItsLabel() {
        ParsedInvoice parsed = DanfsePdfParser.parse(new TestDanfse().bytes());

        assertThat(parsed.number()).isEqualTo("42");
        assertThat(parsed.accessKey()).isEqualTo(TestDanfse.KEY);
        assertThat(parsed.issueDate()).isEqualTo(LocalDate.of(2026, 10, 30));
        assertThat(parsed.competenceDate()).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(parsed.serviceAmount()).isEqualByComparingTo("1000.00");
        assertThat(parsed.unconditionalDiscountAmount()).isEqualByComparingTo("0");
        assertThat(parsed.netAmount()).isEqualByComparingTo("1000.00");
        assertThat(parsed.issWithheldAmount()).isEqualByComparingTo("0");
        assertThat(parsed.irrfWithheldAmount()).isEqualByComparingTo("0");
        assertThat(parsed.inssWithheldAmount()).isEqualByComparingTo("0");
        // O nome do tomador, não o do prestador: os dois têm o mesmo rótulo, em seções diferentes.
        assertThat(parsed.takerName()).isEqualTo("CLIENTE EXEMPLO LTDA");
        assertThat(parsed.takerDocument()).isEqualTo("12345678000195");
        assertThat(parsed.providerDocument()).isEqualTo(InvoiceTestSupport.PROVIDER_CNPJ);
        assertThat(parsed.replacedAccessKey()).isNull();
        assertThat(parsed.homologation()).isFalse();
    }

    /** O desconto do bloco de valores, e não o homônimo do bloco do ISSQN, que vem antes. */
    @Test
    void readsTheDiscountAndTheWithholdingsThatAddUpToTheTotal() {
        TestDanfse danfse = new TestDanfse();
        danfse.discount = "R$ 100,00";
        danfse.issRetention = "Retido pelo Tomador";
        danfse.issAmount = "R$ 45,00";
        danfse.irrf = "R$ 13,50";
        danfse.inss = "R$ 99,00";
        danfse.totalWithheld = "R$ 157,50";
        danfse.net = "R$ 742,50";

        ParsedInvoice parsed = DanfsePdfParser.parse(danfse.bytes());

        assertThat(parsed.unconditionalDiscountAmount()).isEqualByComparingTo("100.00");
        assertThat(parsed.issWithheldAmount()).isEqualByComparingTo("45.00");
        assertThat(parsed.irrfWithheldAmount()).isEqualByComparingTo("13.50");
        assertThat(parsed.inssWithheldAmount()).isEqualByComparingTo("99.00");
        assertThat(parsed.netAmount()).isEqualByComparingTo(new BigDecimal("742.50"));
    }

    @Test
    void anIssThatIsNotWithheldDoesNotCountEvenWithAnAmount() {
        TestDanfse danfse = new TestDanfse();
        danfse.issAmount = "R$ 20,00";

        assertThat(DanfsePdfParser.parse(danfse.bytes()).issWithheldAmount()).isEqualByComparingTo("0");
    }

    @Test
    void anEnvironmentOtherThanProductionIsHomologation() {
        TestDanfse danfse = new TestDanfse();
        danfse.environment = "Homologação";

        assertThat(DanfsePdfParser.parse(danfse.bytes()).homologation()).isTrue();
    }

    @Test
    void aForeignTakerKeepsTheDocumentAsPrinted() {
        TestDanfse danfse = new TestDanfse();
        danfse.takerDocument = "AB123456";
        danfse.takerName = "-";

        ParsedInvoice parsed = DanfsePdfParser.parse(danfse.bytes());

        assertThat(parsed.takerDocument()).isEqualTo("AB123456");
        assertThat(parsed.takerName()).isNull();
    }

    /** PIS, COFINS e CSLL saem somados no DANFSe: só o XML separa. */
    @Test
    void withheldSocialContributionsAskForTheXml() {
        TestDanfse danfse = new TestDanfse();
        danfse.socialContributions = "R$ 46,50";
        danfse.totalWithheld = "R$ 46,50";

        assertThatThrownBy(() -> DanfsePdfParser.parse(danfse.bytes()))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessage(DanfsePdfParser.SOCIAL_CONTRIBUTIONS);
    }

    @Test
    void withholdingsThatDoNotAddUpToTheTotalAskForTheXml() {
        TestDanfse danfse = new TestDanfse();
        danfse.irrf = "R$ 15,00";
        danfse.totalWithheld = "R$ 150,00";

        assertThatThrownBy(() -> DanfsePdfParser.parse(danfse.bytes()))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessage(DanfsePdfParser.WITHHOLDINGS_DONT_ADD_UP);
    }

    /** A chave nacional traz o CNPJ do prestador: se não bate, algo foi lido do lugar errado. */
    @Test
    void aKeyWithoutTheProviderIsNotRecognized() {
        TestDanfse danfse = new TestDanfse();
        danfse.provider = "12.345.678/0001-95";

        assertThatThrownBy(() -> DanfsePdfParser.parse(danfse.bytes()))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessage(DanfsePdfParser.NOT_RECOGNIZED);
    }

    @Test
    void aMissingFieldIsNotRecognized() {
        TestDanfse danfse = new TestDanfse();
        danfse.number = "-";

        assertThatThrownBy(() -> DanfsePdfParser.parse(danfse.bytes()))
                .hasMessage(DanfsePdfParser.NOT_RECOGNIZED);
    }

    @Test
    void aValueOutOfFormatSaysWhichOne() {
        TestDanfse danfse = new TestDanfse();
        danfse.service = "mil reais";

        assertThatThrownBy(() -> DanfsePdfParser.parse(danfse.bytes()))
                .hasMessage("A nota tem um valor fora do formato esperado: mil reais.");
    }

    @Test
    void aScannedPdfOrAnotherDocumentIsNotRecognized() {
        assertThatThrownBy(() -> DanfsePdfParser.parse(TestDanfse.withoutText()))
                .hasMessage(DanfsePdfParser.NOT_RECOGNIZED);
        assertThatThrownBy(() -> DanfsePdfParser.parse(TestPdfs.minimal()))
                .hasMessage(DanfsePdfParser.NOT_RECOGNIZED);
    }
}
