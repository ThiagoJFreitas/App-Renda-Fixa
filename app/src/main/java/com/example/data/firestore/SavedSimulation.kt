package com.example.data.firestore

import androidx.annotation.Keep
import com.example.domain.model.SimulationInput
import com.example.domain.model.TermUnit
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SavedSimulation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String? = null,
    val initialAmount: Double = 10000.0,
    val monthlyContribution: Double = 500.0,
    val termValue: Long = 24L,
    val termUnit: String = TermUnit.MONTHS.name,
    val selicRate: Double = 14.25,
    val cdiRate: Double = 14.15,
    val ipcaRate: Double = 4.50,
    val trRate: Double = 0.90,
    val cdbCdiPercent: Double = 110.0,
    val cdbPrefixedRate: Double = 14.80,
    val cdbIpcaSpread: Double = 7.40,
    val lciLcaCdiPercent: Double = 92.0,
    val criCraIpcaSpread: Double = 7.60,
    val tesouroSelicSpread: Double = 0.08,
    val tesouroPrefixedRate: Double = 14.40,
    val tesouroIpcaSpread: Double = 7.15,
    val fundoDiAdminFee: Double = 0.30,
    val b3CustodyFee: Double = 0.20,
    val bestAssetName: String = "",
    val bestNetAmount: Double = 0.0,
    val totalInvested: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSimulationInput(): SimulationInput = SimulationInput(
        initialAmount = initialAmount,
        monthlyContribution = monthlyContribution,
        termValue = termValue.toInt().coerceIn(1, 36500),
        termUnit = TermUnit.fromNameSafe(termUnit),
        selicRate = selicRate,
        cdiRate = cdiRate,
        ipcaRate = ipcaRate,
        trRate = trRate,
        cdbCdiPercent = cdbCdiPercent,
        cdbPrefixedRate = cdbPrefixedRate,
        cdbIpcaSpread = cdbIpcaSpread,
        lciLcaCdiPercent = lciLcaCdiPercent,
        criCraIpcaSpread = criCraIpcaSpread,
        tesouroSelicSpread = tesouroSelicSpread,
        tesouroPrefixedRate = tesouroPrefixedRate,
        tesouroIpcaSpread = tesouroIpcaSpread,
        fundoDiAdminFee = fundoDiAdminFee,
        b3CustodyFee = b3CustodyFee
    )
}
