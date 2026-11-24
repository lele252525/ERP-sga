package it.sga.anagrafiche;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PartitaIvaTest {

    @ParameterizedTest
    @CsvSource({
            "01234567897, true",
            "12345678903, true",
            "11223344554, true",
            "01234567890, false",
            "1234567890, false",
            "ABCDEFGHILM, false"
    })
    void validazioneCifraDiControllo(String piva, boolean attesa) {
        assertThat(PartitaIva.valida(piva)).isEqualTo(attesa);
    }
}
