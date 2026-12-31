package com.intor.watchtime.util;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class CountryResolver {

    private static final String COUNTRY_HEADER = "CF-IPCountry";
    private static final String DEFAULT_COUNTRY = "PL";
    private static final Set<String> ISO_COUNTRIES = Set.of(Locale.getISOCountries());

    private final HttpServletRequest request;

    public String resolve() {
        String country = request.getHeader(COUNTRY_HEADER);
        if (country == null || !ISO_COUNTRIES.contains(country)) {
            return DEFAULT_COUNTRY;
        }
        return country;
    }
}
