package org.librehu.dialer.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DialStringTest {
    @Test
    fun phoneBookFormatsBecomeDialable() {
        assertEquals("0612345678", PhoneBook.dialString("061-234-5678"))
        assertEquals("+33612345678", PhoneBook.dialString("+33 6 12 34 56 78"))
        assertEquals("+33612345678", PhoneBook.dialString("tel:+33-6-12-34-56-78"))
        assertEquals("0612345678", PhoneBook.dialString("(06) 12.34.56.78"))
        assertEquals("0612345678", PhoneBook.dialString("06\u00a012\u00a034\u00a056\u00a078"))
        assertEquals("*#06#", PhoneBook.dialString("*#06#"))
        assertEquals("0123456789,123", PhoneBook.dialString("01 23 45 67 89,123"))
        assertEquals("", PhoneBook.dialString("  "))
    }
}
