package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja.AmbienteFiscal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("QR Code NFC-e")
class QrCodeNfceTest {

    private static final String CHAVE = "5326121122233300018165001000000123112345678" + "0";

    @Test
    @DisplayName("monta URL com parâmetros e hash SHA-1 do CSC")
    void montaUrlComHash() throws Exception {
        String url = QrCodeNfce.montar(CHAVE, AmbienteFiscal.HOMOLOGACAO, "DF",
                "000001", "CSC-DE-TESTE");

        String parametros = CHAVE + "|2|2|1";
        String hashEsperado = HexFormat.of().withUpperCase().formatHex(
                MessageDigest.getInstance("SHA-1")
                        .digest((parametros + "CSC-DE-TESTE").getBytes(StandardCharsets.UTF_8)));
        assertThat(url).isNotNull()
                .contains("?p=" + parametros + "|" + hashEsperado);
    }

    @Test
    @DisplayName("sem CSC ou sem id do CSC, QR Code fica pendente (null)")
    void semCsc() {
        assertThat(QrCodeNfce.montar(CHAVE, AmbienteFiscal.PRODUCAO, "DF", "000001", null))
                .isNull();
        assertThat(QrCodeNfce.montar(CHAVE, AmbienteFiscal.PRODUCAO, "DF", null, "segredo"))
                .isNull();
        assertThat(QrCodeNfce.montar(CHAVE, AmbienteFiscal.PRODUCAO, "DF", "000001", "  "))
                .isNull();
    }

    @Test
    @DisplayName("UF sem URL de consulta conhecida devolve null em vez de inventar")
    void ufSemUrl() {
        assertThat(QrCodeNfce.urlConsulta("AC", AmbienteFiscal.PRODUCAO)).isNull();
        assertThat(QrCodeNfce.urlConsulta("DF", AmbienteFiscal.PRODUCAO)).isNotBlank();
    }
}
