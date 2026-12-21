package br.com.esteticadeichmann.whatsapp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WhatsAppPhonesTest {

    @Test
    void canonicalAddsCountryCodeForLocalBrazilianNumbers() {
        assertEquals("5541996047556", WhatsAppPhones.canonical("41 99604-7556"));
        assertEquals("5511999998888", WhatsAppPhones.canonical("11999998888"));
        assertEquals("5511998887777", WhatsAppPhones.canonical("+55 (11) 99888-7777"));
    }

    @Test
    void sameNumberMatchesWithOrWithoutCountryCode() {
        assertTrue(WhatsAppPhones.sameNumber("11991001003", "5511991001003"));
        assertFalse(WhatsAppPhones.sameNumber("11991001003", "11991001004"));
    }

    @Test
    void detectsFelipeNumberInCommonFormats() {
        assertTrue(WhatsAppPhones.isFelipeNumber("41996047556"));
        assertTrue(WhatsAppPhones.isFelipeNumber("+55 41 99604-7556"));
        assertTrue(WhatsAppPhones.isFelipeNumber("5541996047556"));
        assertTrue(WhatsAppPhones.isFelipeNumber("5541996047556@s.whatsapp.net"));
        assertFalse(WhatsAppPhones.isFelipeNumber("41999999999"));
    }

    @Test
    void phoneFromJidStripsDeviceSuffix() {
        assertEquals("5511988887777", WhatsAppPhones.phoneFromJid("5511988887777:12@s.whatsapp.net"));
    }

    @Test
    void skipsGroupsBroadcastAndLid() {
        assertTrue(WhatsAppPhones.isNonPersonalJid("1203630@g.us"));
        assertTrue(WhatsAppPhones.isNonPersonalJid("status@broadcast"));
        assertTrue(WhatsAppPhones.isNonPersonalJid("123@lid"));
        assertFalse(WhatsAppPhones.isNonPersonalJid("5511988887777@s.whatsapp.net"));
    }
}
