package com.aike.crm.b2b;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class B2bNormalizerTest {

    @Test
    void normalizesEnglishLegalSuffixesConservatively() {
        assertEquals("acme", B2bNormalizer.company("Acme, Inc."));
        assertEquals("acme", B2bNormalizer.company("ACME GmbH"));
        assertEquals("example b2b", B2bNormalizer.company("Example B2B GmbH"));
    }

    @Test
    void normalizesChineseCompanySuffix() {
        assertEquals("艾氪科技", B2bNormalizer.company("艾氪科技有限公司"));
    }

    @Test
    void lowercasesEmailAndExtractsDomain() {
        assertEquals("buyer@example.test", B2bNormalizer.email(" Buyer@Example.TEST "));
        assertEquals("example.test", B2bNormalizer.emailDomain("Buyer@Example.TEST"));
    }

    @Test
    void blankValuesAreNull() {
        assertNull(B2bNormalizer.email(" "));
        assertNull(B2bNormalizer.company(" "));
    }
}
