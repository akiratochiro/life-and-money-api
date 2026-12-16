package com.akiratochiro.life_and_money_api.invoice;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Lê o PDF de uma NFS-e do padrão nacional (DANFSe v2.0, o PDF gerado pelo emissor nacional),
 * conferido com uma nota real e o XML dela (atualização de 16/12/2026 da decisão 20).
 *
 * <p>O DANFSe é uma grade: cada campo tem um rótulo e, logo abaixo, na mesma coluna, o valor. O
 * PDFBox entrega cada célula como um pedaço de texto com a posição, então o valor é o pedaço logo
 * abaixo do rótulo e alinhado com ele. Rótulos repetidos (o "Nome / Nome Empresarial" do prestador e
 * do tomador) são procurados a partir do título da seção.
 *
 * <p>O PDF só entra se fechar: rótulos todos achados, chave de 50 dígitos com o CNPJ do prestador
 * dentro dela e retenções que somam o total impresso. Senão, a recusa orienta a enviar o XML. PIS,
 * COFINS e CSLL retidos aparecem somados no DANFSe e não dá para separá-los: essa nota também pede
 * o XML.
 *
 * <p>Não lê a chave da nota substituída: uma substituta enviada em PDF não cancela a anterior
 * sozinha. Isso fica no XML, ou no "cancelar" da nota antiga.
 */
public final class DanfsePdfParser {

    static final String NOT_RECOGNIZED = "Não reconhecemos este PDF como o DANFSe da NFS-e nacional. "
            + "Envie o XML da nota, baixado no portal da NFS-e (o mesmo lugar de onde vem o PDF).";
    static final String SOCIAL_CONTRIBUTIONS = "Esta nota tem PIS, COFINS ou CSLL retidos, que o PDF mostra somados. "
            + "Envie o XML da nota, que traz cada valor separado.";
    static final String WITHHOLDINGS_DONT_ADD_UP = "As retenções lidas do PDF não fecham com o total impresso na nota. "
            + "Envie o XML da nota.";

    /** O DANFSe tem uma página; um PDF enorme não é nota. */
    private static final int MAX_PAGES = 3;
    /** Quanto a coluna do valor pode fugir da do rótulo, em pontos. */
    private static final float COLUMN_TOLERANCE = 4;
    /** Até onde, abaixo do rótulo, o valor pode estar, em pontos. As linhas da grade têm cerca de 7. */
    private static final float MAX_GAP = 14;
    private static final float PAGE_HEIGHT = 10_000;

    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");
    private static final Pattern FORMATTED_CPF_OR_CNPJ =
            Pattern.compile("[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}|[0-9]{2}\\.[0-9]{3}\\.[0-9]{3}/[0-9]{4}-[0-9]{2}");
    private static final Pattern MONEY = Pattern.compile("R\\$\\s*[0-9.]+,[0-9]{2}");

    /** Um pedaço de texto do PDF e onde ele começa. {@code y} cresce para baixo e soma a página. */
    record Cell(String text, float x, float y) {
    }

    private DanfsePdfParser() {
    }

    public static ParsedInvoice parse(byte[] pdf) {
        return parse(cells(pdf));
    }

    static ParsedInvoice parse(List<Cell> cells) {
        Grid grid = new Grid(cells);
        if (grid.startingWith("DANFSe").isEmpty()) {
            throw new InvoiceParseException(NOT_RECOGNIZED);
        }

        String accessKey = digits(grid.value(null, "CHAVE DE ACESSO DA NFS-E"));
        String provider = document(grid.value("PRESTADOR / FORNECEDOR", "CNPJ / CPF / NIF"));
        if (accessKey == null || accessKey.length() != 50 || provider == null || !keyHasProvider(accessKey, provider)) {
            throw new InvoiceParseException(NOT_RECOGNIZED);
        }

        String environment = grid.startingWith("Tipo de Ambiente:")
                .map(cell -> cell.text().substring("Tipo de Ambiente:".length()).strip())
                .orElseThrow(() -> new InvoiceParseException(NOT_RECOGNIZED));

        BigDecimal service = money(grid.value("VALOR TOTAL DA NFS-E", "Valor da Operação / Serviço"));
        if (service.signum() <= 0) {
            throw new InvoiceParseException("O valor do serviço da nota precisa ser maior que zero.");
        }

        String issRetention = grid.value("TRIBUTAÇÃO MUNICIPAL (ISSQN)", "Retenção do ISSQN");
        BigDecimal iss = issRetention.toLowerCase().startsWith("não retido")
                ? BigDecimal.ZERO
                : money(grid.value("TRIBUTAÇÃO MUNICIPAL (ISSQN)", "ISSQN Apurado"));
        BigDecimal irrf = money(grid.value("TRIBUTAÇÃO FEDERAL (EXCETO CBS)", "IRRF"));
        BigDecimal inss = money(grid.value("TRIBUTAÇÃO FEDERAL (EXCETO CBS)", "Contribuição Previdenciária - Retida"));
        BigDecimal social = money(grid.value("TRIBUTAÇÃO FEDERAL (EXCETO CBS)", "Contribuições Sociais - Retidas"));
        if (social.signum() != 0) {
            throw new InvoiceParseException(SOCIAL_CONTRIBUTIONS);
        }
        BigDecimal totalWithheld = money(grid.value("VALOR TOTAL DA NFS-E", "Total das Retenções (ISSQN / Federais)"));
        if (totalWithheld.compareTo(iss.add(irrf).add(inss)) != 0) {
            throw new InvoiceParseException(WITHHOLDINGS_DONT_ADD_UP);
        }

        String takerName = grid.value("TOMADOR / ADQUIRENTE", "Nome / Nome Empresarial");
        return new ParsedInvoice(
                required(grid.value(null, "NÚMERO DA NFS-E")),
                accessKey,
                // A emissão da DPS, como no XML (dhEmi); a da NFS-e é o processamento, segundos depois.
                date(grid.value(null, "DATA E HORA DA EMISSÃO DA DPS")),
                date(grid.value(null, "COMPETÊNCIA DA NFS-E")),
                service,
                money(grid.value("VALOR TOTAL DA NFS-E", "Desconto Incondicionado")),
                money(grid.value("VALOR TOTAL DA NFS-E", "Valor Líquido da NFS-e")),
                iss,
                irrf,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                inss,
                empty(takerName) ? null : takerName,
                document(grid.value("TOMADOR / ADQUIRENTE", "CNPJ / CPF / NIF")),
                provider,
                null,
                !"Produção".equalsIgnoreCase(environment));
    }

    /**
     * O texto das células, com a posição. O cache dos fluxos vai para arquivo temporário, não para a
     * memória: um PDF de 2 MB comprimido pode expandir bastante, e a instância gratuita tem pouca RAM.
     */
    static List<Cell> cells(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf, "", null, null, IOUtils.createTempFileOnlyStreamCache())) {
            List<Cell> cells = new ArrayList<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    if (!positions.isEmpty() && !text.isBlank()) {
                        TextPosition first = positions.getFirst();
                        float page = (getCurrentPageNo() - 1) * PAGE_HEIGHT;
                        cells.add(new Cell(text.strip(), first.getXDirAdj(), page + first.getYDirAdj()));
                    }
                }
            };
            stripper.setSortByPosition(true);
            stripper.setStartPage(1);
            stripper.setEndPage(Math.min(MAX_PAGES, document.getNumberOfPages()));
            stripper.getText(document);
            return cells;
        } catch (IOException e) {
            // Protegido por senha, corrompido ou não é PDF.
            throw new InvoiceParseException(NOT_RECOGNIZED, e);
        }
    }

    /**
     * Na chave nacional, depois do município (7), do ambiente gerador (1) e do tipo de inscrição (1),
     * vêm os 14 dígitos do CNPJ do prestador. Conferir os dois mostra que a chave e o CNPJ foram lidos
     * do lugar certo. Um CPF não tem essa posição confirmada, então passa.
     */
    private static boolean keyHasProvider(String accessKey, String provider) {
        return provider.length() != 14 || accessKey.substring(9, 23).equals(provider);
    }

    private static boolean empty(String value) {
        return value == null || value.isBlank() || "-".equals(value);
    }

    private static String required(String value) {
        if (empty(value)) {
            throw new InvoiceParseException(NOT_RECOGNIZED);
        }
        return value;
    }

    private static String digits(String value) {
        return value == null ? null : value.replaceAll("[^0-9]", "");
    }

    /** CPF e CNPJ formatados viram só dígitos, como no XML; um NIF estrangeiro vai como veio. */
    private static String document(String value) {
        if (empty(value)) {
            return null;
        }
        return FORMATTED_CPF_OR_CNPJ.matcher(value).matches() || DIGITS.matcher(value).matches() ? digits(value) : value;
    }

    /** "03/12/2026" ou "03/12/2026 15:17:38". */
    private static LocalDate date(String value) {
        String text = required(value);
        try {
            return LocalDate.parse(text.length() >= 10 ? text.substring(0, 10) : text, BR_DATE);
        } catch (DateTimeParseException e) {
            throw new InvoiceParseException("A nota tem uma data fora do formato esperado: " + text + ".", e);
        }
    }

    /** "R$ 6.500,00"; o traço do DANFSe é zero. */
    private static BigDecimal money(String value) {
        if (value == null) {
            throw new InvoiceParseException(NOT_RECOGNIZED);
        }
        if ("-".equals(value)) {
            return BigDecimal.ZERO;
        }
        if (!MONEY.matcher(value).matches()) {
            throw new InvoiceParseException("A nota tem um valor fora do formato esperado: " + value + ".");
        }
        String plain = value.replace("R$", "").strip().replace(".", "").replace(',', '.');
        return new BigDecimal(plain).setScale(2, RoundingMode.HALF_UP);
    }

    /** As células, procuradas por rótulo. */
    private static final class Grid {
        private final List<Cell> cells;

        Grid(List<Cell> cells) {
            this.cells = cells.stream().sorted(Comparator.comparing(Cell::y).thenComparing(Cell::x)).toList();
        }

        Optional<Cell> startingWith(String prefix) {
            return cells.stream().filter(cell -> cell.text().startsWith(prefix)).findFirst();
        }

        /**
         * O valor abaixo do rótulo, na mesma coluna; nulo se o rótulo ou o valor não estiverem lá.
         *
         * @param section título da seção a partir da qual o rótulo é procurado; nulo para o topo
         */
        String value(String section, String label) {
            float from = Float.NEGATIVE_INFINITY;
            if (section != null) {
                Optional<Cell> title = cells.stream().filter(cell -> cell.text().equals(section)).findFirst();
                if (title.isEmpty()) {
                    return null;
                }
                from = title.get().y() - 1;
            }
            float start = from;
            Optional<Cell> labelCell = cells.stream()
                    .filter(cell -> cell.y() >= start && cell.text().equals(label))
                    .findFirst();
            return labelCell.flatMap(this::below).map(Cell::text).orElse(null);
        }

        private Optional<Cell> below(Cell label) {
            return cells.stream()
                    .filter(cell -> cell.y() > label.y() && cell.y() <= label.y() + MAX_GAP)
                    .filter(cell -> Math.abs(cell.x() - label.x()) <= COLUMN_TOLERANCE)
                    .findFirst();
        }
    }
}
