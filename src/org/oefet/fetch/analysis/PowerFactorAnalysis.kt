package org.oefet.fetch.analysis

import jisa.gui.Plot
import jisa.gui.Series
import jisa.results.DoubleColumn
import jisa.results.ResultList
import org.oefet.fetch.gui.elements.FetChPlot
import org.oefet.fetch.quantities.Gate
import org.oefet.fetch.quantities.PowerFactor
import org.oefet.fetch.quantities.Quantity
import org.oefet.fetch.quantities.Voltage

class PowerFactorAnalysis : Analysis {

    override fun analyse(quantities: List<Quantity<*>>): Analysis.Output {

        val powerFactors = quantities
            .filterIsInstance<PowerFactor>()
            .filter { it.value.isFinite() }

        if (powerFactors.isEmpty()) return Analysis.Output(emptyList(), emptyList())

        val xType = when {
            powerFactors.any { it.getParameter(Gate::class)?.value?.isFinite() == true } -> Gate::class
            powerFactors.any { it.getParameter(Voltage::class)?.value?.isFinite() == true } -> Voltage::class
            else -> return Analysis.Output(emptyList(), emptyList())
        }

        val xExample = powerFactors.firstNotNullOfOrNull { it.getParameter(xType) }
            ?: return Analysis.Output(emptyList(), emptyList())

        val xColumn     = DoubleColumn(xExample.name, xExample.unit)
        val valueColumn = DoubleColumn("Power Factor", "W/mK^2")
        val errorColumn = DoubleColumn("Power Factor Error", "W/mK^2")
        val table       = ResultList(xColumn, valueColumn, errorColumn)

        for (powerFactor in powerFactors) {

            val x = powerFactor.getParameter(xType) ?: continue
            if (!x.value.isFinite()) continue

            table.addData(x.value, powerFactor.value, powerFactor.error)

        }

        if (table.rowCount == 0) return Analysis.Output(emptyList(), emptyList())

        val plot = FetChPlot(
            "Power Factor vs ${xExample.name}",
            xColumn.title,
            valueColumn.title
        )

        plot.createSeries()
            .watch(table, xColumn, valueColumn, errorColumn)
            .setName("Power Factor")
            .setLineVisible(true)
            .setPointOrder(Series.Ordering.X_AXIS)

        val outputTable = Analysis.Tabulated(listOf(xExample), powerFactors.first(), table)
        return Analysis.Output(listOf(outputTable), listOf<Plot>(plot))

    }

}
