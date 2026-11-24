package it.sga.tenant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogoAziendaTest {

    @Test
    void riconosceIlFormatoDalContenutoNonDalNome() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        byte[] gif = {'G', 'I', 'F', '8', '9', 'a', 0, 0};
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes();
        assertThat(LogoAzienda.tipo(png)).isEqualTo("image/png");
        assertThat(LogoAzienda.tipo(jpeg)).isEqualTo("image/jpeg");
        assertThat(LogoAzienda.tipo(gif)).isNull();
        assertThat(LogoAzienda.tipo(svg)).isNull();
        assertThat(LogoAzienda.tipo(new byte[0])).isNull();
    }
}
