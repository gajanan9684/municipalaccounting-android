package org.municipalaccounting.android
import org.junit.Assert.*
import org.junit.Test
class AccountingTest {
    @Test fun exactMoney() { assertEquals(500000000L,Accounting.paise("5000000.00")); assertEquals("0.01",Accounting.amount(1)) }
    @Test fun rejectsFractionalPaise() { assertThrows(ArithmeticException::class.java) {Accounting.paise("1.001")} }
    @Test fun derivesClassification() { assertEquals(3,Accounting.classification("0413222")); assertEquals(4,Accounting.classification("0414821")) }
    @Test fun rejectsInvalidHead() { assertThrows(IllegalArgumentException::class.java) {Accounting.classification("0419821")} }
    @Test fun derivesExcelBudgetClassification() { assertEquals(1,Accounting.classification13("0411211010001")); assertEquals(4,Accounting.classification13("0414821010001")); assertThrows(IllegalArgumentException::class.java) { Accounting.classification13("0415211010001") } }
}
