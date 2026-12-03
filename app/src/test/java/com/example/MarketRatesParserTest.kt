package com.example

import com.example.data.repository.MarketRatesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

class MarketRatesParserTest {

    @Test
    fun parsesTesouroTransparenteCsvLatestActiveBonds() {
        val csv = """
            Tipo Titulo;Data Vencimento;Data Base;Taxa Compra Manha;Taxa Venda Manha;PU Compra Manha;PU Venda Manha;PU Base Manha
            Tesouro IPCA+;15/05/2035;25/11/2026;6,90;7,02;2100,50;2050,00;2048,00
            Tesouro IPCA+;15/05/2035;27/11/2026;7,15;7,27;2150,25;2100,00;2098,00
            Tesouro Selic;01/03/2029;27/11/2026;0,08;0,09;15600,00;15590,00;15585,00
            Tesouro Prefixado;01/01/2028;27/11/2026;14,40;14,52;780,10;776,00;775,50
            Tesouro Prefixado;01/01/2024;27/11/2026;10,00;10,12;990,00;989,00;988,00
        """.trimIndent()

        // Fixed reference "now" in Nov 2026
        val nov2026Ms = 1796000000000L
        val bonds = MarketRatesRepository.parseTesouroTransparenteCsv(
            BufferedReader(StringReader(csv)),
            nowMs = nov2026Ms
        )

        assertEquals(3, bonds.size)
        val pre = bonds.first { it.category == "Tesouro Prefixado" }
        val selic = bonds.first { it.category == "Tesouro Selic" }
        val ipca = bonds.first { it.category == "Tesouro IPCA+" }

        assertEquals(14.40, pre.annualBuyRate, 0.001)
        assertEquals("01/01/2028", pre.maturityDate)
        assertEquals(0.08, selic.annualBuyRate, 0.001)
        assertEquals(7.15, ipca.annualBuyRate, 0.001)
        assertTrue(ipca.name.contains("2035"))
    }

    @Test
    fun parsesDescendingGovBrCsvWithEarlyStop() {
        val sb = StringBuilder()
        sb.appendLine("Tipo Titulo;Data Vencimento;Data Base;Taxa Compra Manha;Taxa Venda Manha;PU Compra Manha;PU Venda Manha;PU Base Manha")
        sb.appendLine("Tesouro Selic;01/03/2029;01/12/2026;0,06;0,07;20389,92;20374,91;20374,91")
        sb.appendLine("Tesouro Prefixado;01/01/2028;01/12/2026;13,46;13,58;872,57;871,14;871,14")
        sb.appendLine("Tesouro IPCA+;15/05/2035;01/12/2026;7,47;7,59;2612,38;2580,00;2580,00")
        sb.appendLine("Tesouro IGPM+ com Juros Semestrais;01/01/2031;01/12/2026;7,59;7,71;8203,12;8150,00;8150,00")
        // Add 60 older-day rows followed by a sentinel line that must never be reached
        repeat(60) { idx ->
            sb.appendLine("Tesouro Selic;01/03/2029;30/11/2026;0,05;0,06;20380,47;20365,46;20365,46")
        }
        sb.appendLine("Tesouro Prefixado;01/01/2039;01/12/2026;99,99;99,99;100,00;100,00;100,00")

        val dec2026Ms = 1796200000000L
        val bonds = MarketRatesRepository.parseTesouroTransparenteCsv(
            BufferedReader(StringReader(sb.toString())),
            nowMs = dec2026Ms
        )

        assertEquals(4, bonds.size)
        assertTrue(bonds.none { it.annualBuyRate > 50.0 })
        val igpm = bonds.first { it.category == "Tesouro IGP-M+" }
        assertTrue(igpm.rateDisplay.startsWith("IGP-M +"))
    }
}
