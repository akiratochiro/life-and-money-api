package com.akiratochiro.life_and_money_api.invoice;

/**
 * De onde vieram os valores: do XML ou do PDF (DANFSe), os dois lidos e travados. {@code MANUAL}
 * continua no enum e no {@code CHECK} do banco, sem uso, para um preenchimento à mão no futuro.
 */
public enum InvoiceSource {
    XML,
    PDF,
    MANUAL
}
