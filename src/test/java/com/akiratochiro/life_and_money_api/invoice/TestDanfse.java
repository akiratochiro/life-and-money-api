package com.akiratochiro.life_and_money_api.invoice;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Um DANFSe v2.0 sintético, com dados fictícios, desenhado nas mesmas posições do PDF real do emissor
 * nacional (conferido com uma nota de verdade, que não entra no repositório). Cada célula é um texto
 * solto na página, como no original: rótulo em cima, valor embaixo, na mesma coluna.
 */
final class TestDanfse {

    /** A chave com o CNPJ do prestador da fixture nas posições 10 a 23, como na chave nacional. */
    static final String KEY = "3550308" + "2" + "2" + InvoiceTestSupport.PROVIDER_CNPJ + "0000000000042" + "2610" + "123456789" + "0";

    private static final float[] COLUMNS = {16, 161, 306, 451};

    String environment = "Produção";
    String accessKey = KEY;
    String number = "42";
    String competence = "31/10/2026";
    String dpsIssue = "30/10/2026 10:00:00";
    String provider = "11.222.333/0001-81";
    String takerDocument = "12.345.678/0001-95";
    String takerName = "CLIENTE EXEMPLO LTDA";
    String issRetention = "Não Retido";
    String issAmount = "-";
    String irrf = "-";
    String inss = "-";
    String socialContributions = "-";
    String service = "R$ 1.000,00";
    String discount = "-";
    String totalWithheld = "-";
    String net = "R$ 1.000,00";

    private final List<Object[]> cells = new ArrayList<>();

    byte[] bytes() {
        cells.clear();
        text(270, 19, 9, "DANFSe v2.0");
        text(443, 23, 8, "São Paulo / SP");
        text(443, 38, 6, "Tipo de Ambiente: " + environment);
        row(49, 7, "CHAVE DE ACESSO DA NFS-E");
        row(56, 7, accessKey);
        row(72, 7, "NÚMERO DA NFS-E", "COMPETÊNCIA DA NFS-E", "DATA E HORA DA EMISSÃO DA NFS-E");
        row(79, 7, number, competence, dpsIssue);
        row(91, 7, "NÚMERO DA DPS", "SÉRIE DA DPS", "DATA E HORA DA EMISSÃO DA DPS");
        row(98, 7, "1", "1", dpsIssue);
        row(131, 6, "PRESTADOR / FORNECEDOR", "CNPJ / CPF / NIF", "Indicador Municipal (Inscrição)", "Telefone");
        row(137, 7, null, provider, "-", "-");
        row(149, 6, "Nome / Nome Empresarial", null, "Município / Sigla UF", "Código IBGE / CEP");
        row(155, 7, "ANA DESIGN LTDA", null, "São Paulo / SP", "3550308 / 01001-000");
        row(204, 6, "TOMADOR / ADQUIRENTE", "CNPJ / CPF / NIF", "Indicador Municipal (Inscrição)", "Telefone");
        row(210, 7, null, takerDocument, "-", "-");
        row(222, 6, "Nome / Nome Empresarial", null, "Município / Sigla UF", "Código IBGE / CEP");
        row(229, 7, takerName, null, "São Paulo / SP", "3550308 / 01310-200");
        row(469, 6, "TRIBUTAÇÃO MUNICIPAL (ISSQN)", "Tipo de Tributação do ISSQN", "Município / Sigla UF / País da Incidência do ISSQN");
        row(476, 7, null, "Operação Tributável", "São Paulo / SP");
        row(506, 6, "Benefício Municipal", "Cálculo do BM", "Total Deduções/Reduções", "Desconto Incondicionado");
        row(513, 7, "-", "-", "-", "-");
        row(524, 6, "BC ISSQN", "Alíquota Aplicada", "Retenção do ISSQN", "ISSQN Apurado");
        row(531, 7, "-", "-", issRetention, issAmount);
        row(542, 6, "TRIBUTAÇÃO FEDERAL (EXCETO CBS)", "IRRF", "Contribuição Previdenciária - Retida", "Contribuições Sociais - Retidas");
        row(549, 7, null, irrf, inss, socialContributions);
        row(652, 6, "VALOR TOTAL DA NFS-E", "Valor da Operação / Serviço", "Desconto Incondicionado", "Desconto Condicionado");
        row(659, 7, null, service, discount, "-");
        row(672, 6, "Total das Retenções (ISSQN / Federais)", "Valor Líquido da NFS-e", "Total do IBS/CBS", "Valor Líquido da NFS-e + IBS/CBS");
        row(679, 7, totalWithheld, net, "-", net);
        return render();
    }

    /** Um PDF de uma página, sem texto nenhum: o que sai de uma nota escaneada. */
    static byte[] withoutText() {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage(PDRectangle.A4));
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void row(float y, float size, String... texts) {
        for (int i = 0; i < texts.length; i++) {
            if (texts[i] != null) {
                text(COLUMNS[i], y, size, texts[i]);
            }
        }
    }

    private void text(float x, float y, float size, String text) {
        cells.add(new Object[]{x, y, size, text});
    }

    private byte[] render() {
        PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            float height = page.getMediaBox().getHeight();
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                for (Object[] cell : cells) {
                    content.beginText();
                    content.setFont(font, (float) cell[2]);
                    content.newLineAtOffset((float) cell[0], height - (float) cell[1]);
                    content.showText((String) cell[3]);
                    content.endText();
                }
            }
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
