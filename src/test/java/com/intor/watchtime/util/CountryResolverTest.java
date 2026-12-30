package com.intor.watchtime.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class CountryResolverTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"DE, DE", "PL, PL", "XX, PL", "T1, PL"})
    @DisplayName("a real country is used, an unknown one or Tor falls back to Poland")
    void resolvesCountryFromHeader(String header, String expected) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("CF-IPCountry", header);

        assertThat(new CountryResolver(request).resolve()).isEqualTo(expected);
    }

    @Test
    @DisplayName("a request without the header falls back to Poland")
    void fallsBackToPolandWithoutHeader() {
        assertThat(new CountryResolver(new MockHttpServletRequest()).resolve()).isEqualTo("PL");
    }
}
