package org.oefet.fetch.analysis

import jisa.experiment.Combination
import jisa.gui.Plot
import jisa.gui.Series
import jisa.results.*
import org.oefet.fetch.gui.elements.FetChPlot
import org.oefet.fetch.quantities.*

class SeebeckConductivityAnalysis : Analysis {

    override fun analyse(quantities: List<Quantity<*>>): Analysis.Output {

        val pairs = ThermoelectricPairing.find(quantities).filter {
            it.seebeck.value.isFinite() && it.conductivity.value.isFinite()
        }

        if (pairs.isEmpty()) return Analysis.Output(emptyList(), emptyList())

        val parameterExamples = pairs
            .flatMap { ThermoelectricPairing.parametersFor(it) }
            .distinctBy { it::class }

        val varied = parameterExamples.filter { parameter ->
            pairs.mapNotNull { pair ->
                ThermoelectricPairing.parametersFor(pair)
                    .find { it::class == parameter::class }
                    ?.value
            }.distinct().size > 1
        }

        val columns = varied.map {

            when (it.value) {
                is String  -> StringColumn(it.name, it.unit)
                is Int     -> IntColumn(it.name, it.unit)
                is Boolean -> BooleanColumn(it.name, it.unit)
                is Number  -> DoubleColumn(it.name, it.unit)
                else       -> StringColumn(it.name, it.unit)
            } as Column<*>

        }.toMutableList()

        val conductivityColumn      = DoubleColumn("Conductivity", "S/cm")
        val conductivityErrorColumn = DoubleColumn("Conductivity Error", "S/cm")
        val seebeckColumn           = DoubleColumn("Seebeck Coefficient", "V/K")
        val seebeckErrorColumn      = DoubleColumn("Seebeck Coefficient Error", "V/K")

        columns += conductivityColumn
        columns += conductivityErrorColumn
        columns += seebeckColumn
        columns += seebeckErrorColumn

        val table = ResultList(columns)

        for (pair in pairs) {

            val parameters = ThermoelectricPairing.parametersFor(pair)

            table.addRow { row ->

                for ((index, example) in varied.withIndex()) {

                    val column    = columns[index] as Column<Any>
                    val parameter = parameters.find { it::class == example::class }

                    row[column] = when (val value = parameter?.value) {
                        null                                     -> null
                        is String, is Int, is Boolean, is Number -> value
                        else                                     -> value.toString()
                    }

                }

                row[conductivityColumn]      = pair.conductivity.value
                row[conductivityErrorColumn] = pair.conductivity.error
                row[seebeckColumn]           = pair.seebeck.value
                row[seebeckErrorColumn]      = pair.seebeck.error

            }

        }

        val plot = FetChPlot(
            "Seebeck Coefficient vs Conductivity",
            conductivityColumn.title,
            seebeckColumn.title
        )

        val splitBy = columns.take(varied.size)
        val series  = plot.createSeries()
            .watch(table, conductivityColumn, seebeckColumn, seebeckErrorColumn)
            .setName("Seebeck Coefficient")
            .setLineVisible(false)
            .setPointOrder(Series.Ordering.X_AXIS)

        if (splitBy.isNotEmpty()) {

            series.split(
                { row -> Combination(*splitBy.map { row[it] }.toTypedArray()) },
                { row ->
                    splitBy.map { column -> "${column.name} = ${row[column]} ${column.units}" }
                        .joinToString("\n") + "\n"
                }
            )

            plot.isLegendVisible = true

        } else {
            plot.isLegendVisible = false
        }

        val outputTable = Analysis.Tabulated(varied, pairs.first().seebeck, table)
        return Analysis.Output(listOf(outputTable), listOf<Plot>(plot))

    }

}
