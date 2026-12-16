package com.akiratochiro.life_and_money_api.invoice;

import java.nio.charset.StandardCharsets;

/**
 * Um PDF mínimo para os testes. O app reconhece o tipo pelos primeiros bytes ("%PDF-"), e os
 * comprovantes são só guardados, então não precisa de um PDF desenhado. Para a nota em PDF, que é
 * lida, use o {@link TestDanfse}.
 */
public final class TestPdfs {

    private TestPdfs() {
    }

    public static byte[] minimal() {
        return "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    }
}
